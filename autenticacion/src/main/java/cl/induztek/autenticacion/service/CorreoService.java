package cl.induztek.autenticacion.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import cl.induztek.autenticacion.model.SolicitudCuenta;
import cl.induztek.autenticacion.model.Usuario;

@Service
public class CorreoService {
    private static final Logger LOGGER = LoggerFactory.getLogger(CorreoService.class);

    private final JavaMailSender mailSender;
    private final String remitente;
    private final boolean configurado;

    public CorreoService(JavaMailSender mailSender, @Value("${recuperacion.remitente}") String remitente,
            @Value("${spring.mail.username:}") String cuentaCorreo) {
        this.mailSender = mailSender;
        this.remitente = remitente.isBlank() ? "no-responder@induztek.cl" : remitente;
        this.configurado = !cuentaCorreo.isBlank();
    }

    public void enviarClaveTemporal(Usuario usuario, String claveTemporal) {
        if (!configurado) {
            throw new MailSendException("El correo no está configurado");
        }
        String tipoCuenta = Usuario.ROL_CLIENTE.equals(usuario.getRol()) ? "empresa cliente" : "técnico";
        mailSender.send(crearCorreo(usuario.getCorreo(), "Tu cuenta en Induztek",
                "Hola " + usuario.getNombre() + ",\n\n"
                + "Tu cuenta de " + tipoCuenta + " en Induztek está lista.\n"
                + "Correo de acceso: " + usuario.getCorreo() + "\n"
                + "Contraseña temporal: " + claveTemporal + "\n\n"
                + "La primera vez que ingreses, la app te pedirá crear tu propia contraseña."));
    }

    public void enviarCodigoRecuperacion(Usuario usuario, String codigo, long minutosValidez) {
        if (!configurado) {
            throw new MailSendException("El correo no está configurado");
        }
        mailSender.send(crearCorreo(usuario.getCorreo(), "Induztek - Código para restablecer tu contraseña",
                "Hola " + usuario.getNombre() + ",\n\n"
                + "Tu código para restablecer la contraseña es: " + codigo + "\n\n"
                + "Vence en " + minutosValidez + " minutos. Si no lo pediste, ignora este correo."));
    }

    public boolean enviarRechazoSolicitud(SolicitudCuenta solicitud) {
        if (!configurado) {
            LOGGER.warn("El correo no está configurado; no se avisó el rechazo de la solicitud con ID {}", solicitud.getId());
            return false;
        }
        SimpleMailMessage correo = crearCorreo(solicitud.getCorreo(), "Induztek - Revisamos tu solicitud de cuenta",
                "Hola " + solicitud.getContactoNombre() + ",\n\n"
                + "Revisamos la solicitud de cuenta de " + solicitud.getRazonSocial()
                + " (RUT " + solicitud.getRut() + ") y por ahora no podemos aprobarla.\n"
                + "Motivo: " + solicitud.getMotivoRechazo() + "\n\n"
                + "Si corriges los datos, puedes enviar una nueva solicitud desde la app.");
        try {
            mailSender.send(correo);
            return true;
        } catch (MailException e) {
            LOGGER.warn("No se pudo avisar el rechazo de la solicitud con ID: {}", solicitud.getId());
            return false;
        }
    }

    private SimpleMailMessage crearCorreo(String destinatario, String asunto, String texto) {
        SimpleMailMessage correo = new SimpleMailMessage();
        correo.setFrom(remitente);
        correo.setTo(destinatario);
        correo.setSubject(asunto);
        correo.setText(texto);
        return correo;
    }
}
