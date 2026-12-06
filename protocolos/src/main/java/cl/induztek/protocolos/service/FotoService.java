package cl.induztek.protocolos.service;

import cl.induztek.protocolos.exception.AccesoDenegadoException;
import cl.induztek.protocolos.exception.RecursoNoEncontradoException;
import cl.induztek.protocolos.exception.ServicioNoDisponibleException;
import cl.induztek.protocolos.exception.SolicitudInvalidaException;
import cl.induztek.protocolos.model.FotoRespuestaDTO;
import cl.induztek.protocolos.security.UsuarioToken;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FotoService {

    private static final int TAMANO_MAXIMO = 5 * 1024 * 1024;
    private static final String PREFIJO_URL = "/api/protocolos/fotos/";
    private static final String PATRON_NOMBRE = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png)";
    private static final Pattern NOMBRE_FOTO = Pattern.compile(PATRON_NOMBRE);
    private static final Pattern URL_FOTO = Pattern.compile(PREFIJO_URL + PATRON_NOMBRE);
    private static final byte[] FIRMA_JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] FIRMA_PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

    private final Path directorio;

    public FotoService(@Value("${fotos.directorio:fotos}") String directorio) {
        this.directorio = Path.of(directorio);
    }

    public FotoRespuestaDTO guardar(MultipartFile archivo, UsuarioToken usuario) {
        if (!"TECNICO".equals(usuario.rol())) {
            throw new AccesoDenegadoException("Solo un técnico puede subir fotos");
        }
        if (archivo == null || archivo.isEmpty()) {
            throw new SolicitudInvalidaException("La foto está vacía");
        }
        if (archivo.getSize() > TAMANO_MAXIMO) {
            throw new SolicitudInvalidaException("La foto supera los 5 MB");
        }

        try {
            byte[] contenido = archivo.getBytes();
            String extension = detectarExtension(contenido);
            String nombre = UUID.randomUUID() + extension;
            Files.createDirectories(directorio);
            Files.write(directorio.resolve(nombre), contenido, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return new FotoRespuestaDTO(PREFIJO_URL + nombre);
        } catch (IOException e) {
            throw new ServicioNoDisponibleException("No se pudo guardar la foto");
        }
    }

    public FotoDescargada leer(String nombre) {
        if (nombre == null || !NOMBRE_FOTO.matcher(nombre).matches()) {
            throw new RecursoNoEncontradoException("Foto no encontrada");
        }

        try {
            byte[] contenido = Files.readAllBytes(directorio.resolve(nombre));
            String tipo = nombre.endsWith(".jpg") ? "image/jpeg" : "image/png";
            return new FotoDescargada(contenido, tipo);
        } catch (NoSuchFileException e) {
            throw new RecursoNoEncontradoException("Foto no encontrada");
        } catch (IOException e) {
            throw new ServicioNoDisponibleException("No se pudo leer la foto");
        }
    }

    public static boolean esUrlDeFoto(String url) {
        return url != null && URL_FOTO.matcher(url).matches();
    }

    private String detectarExtension(byte[] contenido) {
        if (empiezaCon(contenido, FIRMA_JPG)) {
            return ".jpg";
        }
        if (empiezaCon(contenido, FIRMA_PNG)) {
            return ".png";
        }
        throw new SolicitudInvalidaException("Solo se aceptan fotos JPG o PNG");
    }

    private boolean empiezaCon(byte[] contenido, byte[] firma) {
        return contenido.length >= firma.length
                && Arrays.equals(contenido, 0, firma.length, firma, 0, firma.length);
    }

    public record FotoDescargada(byte[] contenido, String tipo) {
    }
}
