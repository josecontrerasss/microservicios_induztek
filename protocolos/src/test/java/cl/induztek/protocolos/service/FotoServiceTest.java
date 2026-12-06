package cl.induztek.protocolos.service;

import cl.induztek.protocolos.exception.AccesoDenegadoException;
import cl.induztek.protocolos.exception.RecursoNoEncontradoException;
import cl.induztek.protocolos.exception.ServicioNoDisponibleException;
import cl.induztek.protocolos.exception.SolicitudInvalidaException;
import cl.induztek.protocolos.model.FotoRespuestaDTO;
import cl.induztek.protocolos.security.UsuarioToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FotoServiceTest {

    private static final String PREFIJO_URL = "/api/protocolos/fotos/";
    private static final String UUID_FOTO = "123e4567-e89b-12d3-a456-426614174000";
    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x01};
    private static final byte[] PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x01};

    @TempDir
    private Path temporal;

    private final UsuarioToken tecnico = new UsuarioToken(1L, "TECNICO");
    private final UsuarioToken cliente = new UsuarioToken(3L, "CLIENTE");

    private Path directorio;
    private FotoService service;

    @BeforeEach
    void setUp() {
        directorio = temporal.resolve("fotos");
        service = new FotoService(directorio.toString());
    }

    @Test
    @DisplayName("Guarda una foto JPG según su firma aunque se anuncie como PNG")
    void guardarJpgCreaArchivoYDevuelveUrl() throws IOException {
        MockMultipartFile archivo = new MockMultipartFile("archivo", "prueba.png", "image/png", JPG);

        FotoRespuestaDTO respuesta = service.guardar(archivo, tecnico);

        String url = respuesta.getUrl();
        assertThat(FotoService.esUrlDeFoto(url)).isTrue();
        assertThat(url).startsWith(PREFIJO_URL).endsWith(".jpg");
        Path foto = directorio.resolve(url.substring(PREFIJO_URL.length()));
        assertThat(foto).isRegularFile();
        assertThat(Files.readAllBytes(foto)).isEqualTo(JPG);
    }

    @Test
    @DisplayName("Guarda una foto PNG según su firma aunque se anuncie como JPG")
    void guardarPngCreaArchivoYDevuelveUrl() throws IOException {
        MockMultipartFile archivo = new MockMultipartFile("archivo", "prueba.jpg", "image/jpeg", PNG);

        FotoRespuestaDTO respuesta = service.guardar(archivo, tecnico);

        String url = respuesta.getUrl();
        assertThat(FotoService.esUrlDeFoto(url)).isTrue();
        assertThat(url).startsWith(PREFIJO_URL).endsWith(".png");
        Path foto = directorio.resolve(url.substring(PREFIJO_URL.length()));
        assertThat(foto).isRegularFile();
        assertThat(Files.readAllBytes(foto)).isEqualTo(PNG);
    }

    @Test
    @DisplayName("Rechaza una foto nula o vacía")
    void guardarFotoNulaOVaciaLanzaSolicitudInvalida() {
        MockMultipartFile archivo = new MockMultipartFile("archivo", new byte[0]);

        assertThatThrownBy(() -> service.guardar(null, tecnico))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("La foto está vacía");
        assertThatThrownBy(() -> service.guardar(archivo, tecnico))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("La foto está vacía");
    }

    @Test
    @DisplayName("Solo un técnico puede guardar una foto")
    void guardarComoClienteLanzaAccesoDenegado() {
        MockMultipartFile archivo = new MockMultipartFile("archivo", JPG);

        assertThatThrownBy(() -> service.guardar(archivo, cliente))
                .isInstanceOf(AccesoDenegadoException.class)
                .hasMessage("Solo un técnico puede subir fotos");
    }

    @Test
    @DisplayName("Rechaza una foto que supera los 5 MB")
    void guardarFotoDemasiadoGrandeLanzaSolicitudInvalida() {
        byte[] contenido = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(JPG, 0, contenido, 0, JPG.length);
        MockMultipartFile archivo = new MockMultipartFile("archivo", contenido);

        assertThatThrownBy(() -> service.guardar(archivo, tecnico))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("La foto supera los 5 MB");
    }

    @Test
    @DisplayName("Rechaza bytes que no corresponden a JPG ni PNG")
    void guardarBytesInvalidosLanzaSolicitudInvalida() {
        MockMultipartFile archivo = new MockMultipartFile("archivo", "prueba.jpg", "image/jpeg", new byte[] {0x01, 0x02});

        assertThatThrownBy(() -> service.guardar(archivo, tecnico))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("Solo se aceptan fotos JPG o PNG");
        assertThat(directorio).doesNotExist();
    }

    @Test
    @DisplayName("No se puede guardar cuando la ruta del directorio es un archivo")
    void guardarConErrorDeEscrituraLanzaServicioNoDisponible() throws IOException {
        Files.createFile(directorio);
        MockMultipartFile archivo = new MockMultipartFile("archivo", JPG);

        assertThatThrownBy(() -> service.guardar(archivo, tecnico))
                .isInstanceOf(ServicioNoDisponibleException.class)
                .hasMessage("No se pudo guardar la foto");
    }

    @Test
    @DisplayName("Leer fotos existentes devuelve sus bytes y el tipo de cada imagen")
    void leerFotosExistentesDevuelveBytesYTipo() throws IOException {
        Files.createDirectory(directorio);
        String nombreJpg = UUID_FOTO + ".jpg";
        String nombrePng = UUID_FOTO + ".png";
        Files.write(directorio.resolve(nombreJpg), JPG);
        Files.write(directorio.resolve(nombrePng), PNG);

        FotoService.FotoDescargada jpg = service.leer(nombreJpg);
        FotoService.FotoDescargada png = service.leer(nombrePng);

        assertThat(jpg.contenido()).isEqualTo(JPG);
        assertThat(jpg.tipo()).isEqualTo("image/jpeg");
        assertThat(png.contenido()).isEqualTo(PNG);
        assertThat(png.tipo()).isEqualTo("image/png");
    }

    @Test
    @DisplayName("Un nombre de foto inválido devuelve foto no encontrada")
    void leerNombreInvalidoLanzaRecursoNoEncontrado() {
        assertThatThrownBy(() -> service.leer("../secreto.jpg"))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Foto no encontrada");
    }

    @Test
    @DisplayName("Un nombre válido sin archivo devuelve foto no encontrada")
    void leerNombreValidoInexistenteLanzaRecursoNoEncontrado() throws IOException {
        Files.createDirectory(directorio);

        assertThatThrownBy(() -> service.leer(UUID_FOTO + ".jpg"))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Foto no encontrada");
    }

    @Test
    @DisplayName("Un error de lectura devuelve servicio no disponible")
    void leerConErrorLanzaServicioNoDisponible() throws IOException {
        String nombre = UUID_FOTO + ".jpg";
        Files.createDirectories(directorio.resolve(nombre));

        assertThatThrownBy(() -> service.leer(nombre))
                .isInstanceOf(ServicioNoDisponibleException.class)
                .hasMessage("No se pudo leer la foto");
    }

    @Test
    @DisplayName("Solo se aceptan URLs de fotos con el prefijo, UUID y extensión esperados")
    void esUrlDeFotoValidaFormatoCompleto() {
        assertThat(FotoService.esUrlDeFoto(PREFIJO_URL + UUID_FOTO + ".jpg")).isTrue();
        assertThat(FotoService.esUrlDeFoto(PREFIJO_URL + UUID_FOTO + ".png")).isTrue();
        assertThat(FotoService.esUrlDeFoto(null)).isFalse();
        assertThat(FotoService.esUrlDeFoto("")).isFalse();
        assertThat(FotoService.esUrlDeFoto("/protocolos/fotos/" + UUID_FOTO + ".jpg")).isFalse();
        assertThat(FotoService.esUrlDeFoto(PREFIJO_URL + "123E4567-e89b-12d3-a456-426614174000.jpg")).isFalse();
        assertThat(FotoService.esUrlDeFoto(PREFIJO_URL + UUID_FOTO + ".gif")).isFalse();
        assertThat(FotoService.esUrlDeFoto(PREFIJO_URL + "subcarpeta/" + UUID_FOTO + ".jpg")).isFalse();
        assertThat(FotoService.esUrlDeFoto(PREFIJO_URL + UUID_FOTO + ".jpg?version=1")).isFalse();
    }
}
