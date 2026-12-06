package cl.induztek.autenticacion.service;

import static org.mockito.Mockito.verifyNoInteractions;
import cl.induztek.autenticacion.model.SolicitudCuenta;
import cl.induztek.autenticacion.model.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CorreoServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @Test
    @DisplayName("El correo de un técnico incluye la clave temporal y usa el remitente configurado")
    void enviarClaveTemporalTecnico() {
        CorreoService service = new CorreoService(mailSender, "cuentas@induztek.cl", "induztekapp@gmail.com");
        Usuario tecnico = usuario("Pedro Soto", "pedro@induztek.cl", Usuario.ROL_TECNICO);

        service.enviarClaveTemporal(tecnico, "Tec123456!");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage correo = captor.getValue();
        assertThat(correo.getTo()).containsExactly("pedro@induztek.cl");
        assertThat(correo.getFrom()).isEqualTo("cuentas@induztek.cl");
        assertThat(correo.getSubject()).isEqualTo("Tu cuenta en Induztek");
        assertThat(correo.getText()).contains("Hola Pedro Soto", "cuenta de técnico",
                "Correo de acceso: pedro@induztek.cl", "Tec123456!",
                "la app te pedirá crear tu propia contraseña");
    }

    @Test
    @DisplayName("El correo de una empresa cliente identifica el tipo de cuenta y usa el remitente por defecto si está vacío")
    void enviarClaveTemporalClienteConRemitenteVacio() {
        CorreoService service = new CorreoService(mailSender, "", "induztekapp@gmail.com");
        Usuario cliente = usuario("Servicios del Sur SpA", "contacto@empresa.cl", Usuario.ROL_CLIENTE);

        service.enviarClaveTemporal(cliente, "Cli123456!");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage correo = captor.getValue();
        assertThat(correo.getFrom()).isEqualTo("no-responder@induztek.cl");
        assertThat(correo.getText()).contains("Hola Servicios del Sur SpA", "cuenta de empresa cliente",
                "Correo de acceso: contacto@empresa.cl", "Cli123456!");
    }

    @Test
    @DisplayName("Si falla el envío de la clave temporal, el error llega a quien crea la cuenta")
    void enviarClaveTemporalConFallo() {
        CorreoService service = new CorreoService(mailSender, "cuentas@induztek.cl", "induztekapp@gmail.com");
        Usuario tecnico = usuario("Pedro Soto", "pedro@induztek.cl", Usuario.ROL_TECNICO);
        doThrow(new MailSendException("No se pudo enviar el correo"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> service.enviarClaveTemporal(tecnico, "Tec123456!"))
                .isInstanceOf(MailSendException.class);

        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    private Usuario usuario(String nombre, String correo, String rol) {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setNombre(nombre);
        usuario.setCorreo(correo);
        usuario.setRol(rol);
        return usuario;
    }

    @Test
    @DisplayName("Sin cuenta de correo configurada no intenta enviar la clave temporal y avisa el error")
    void sinCorreoConfiguradoNoEnvia() {
        CorreoService service = new CorreoService(mailSender, "cuentas@induztek.cl", "");
        Usuario usuario = new Usuario();
        usuario.setId(9L);
        usuario.setCorreo("tecnico@induztek.cl");
        usuario.setRol(Usuario.ROL_TECNICO);

        assertThatThrownBy(() -> service.enviarClaveTemporal(usuario, "Tec123456!"))
                .isInstanceOf(MailSendException.class)
                .hasMessage("El correo no está configurado");
        verifyNoInteractions(mailSender);
    }

    @Test
    @DisplayName("El código de recuperación llega al correo del usuario con el código y los minutos de validez")
    void enviarCodigoRecuperacion() {
        CorreoService service = new CorreoService(mailSender, "", "induztekapp@gmail.com");
        Usuario cliente = usuario("Juan", "cliente@induztek.cl", Usuario.ROL_CLIENTE);

        service.enviarCodigoRecuperacion(cliente, "482913", 15);

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage correo = captor.getValue();
        assertThat(correo.getFrom()).isEqualTo("no-responder@induztek.cl");
        assertThat(correo.getTo()).containsExactly("cliente@induztek.cl");
        assertThat(correo.getSubject()).isEqualTo("Induztek - Código para restablecer tu contraseña");
        assertThat(correo.getText()).contains("Hola Juan", "482913", "Vence en 15 minutos");
    }

    @Test
    @DisplayName("Sin cuenta de correo configurada, el código de recuperación lanza error sin intentar enviar")
    void enviarCodigoRecuperacionSinCorreoConfigurado() {
        CorreoService service = new CorreoService(mailSender, "cuentas@induztek.cl", "");
        Usuario cliente = usuario("Juan", "cliente@induztek.cl", Usuario.ROL_CLIENTE);

        assertThatThrownBy(() -> service.enviarCodigoRecuperacion(cliente, "482913", 15))
                .isInstanceOf(MailSendException.class)
                .hasMessage("El correo no está configurado");
        verifyNoInteractions(mailSender);
    }

    @Test
    @DisplayName("Si falla el envío del código de recuperación, el error se propaga")
    void enviarCodigoRecuperacionConFallo() {
        CorreoService service = new CorreoService(mailSender, "cuentas@induztek.cl", "induztekapp@gmail.com");
        Usuario cliente = usuario("Juan", "cliente@induztek.cl", Usuario.ROL_CLIENTE);
        doThrow(new MailSendException("Gmail rechazó la conexión"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> service.enviarCodigoRecuperacion(cliente, "482913", 15))
                .isInstanceOf(MailSendException.class)
                .hasMessage("Gmail rechazó la conexión");
    }

    @Test
    @DisplayName("El rechazo de una solicitud de cuenta llega al correo del solicitante con el motivo")
    void enviarRechazoSolicitud() {
        CorreoService service = new CorreoService(mailSender, "cuentas@induztek.cl", "induztekapp@gmail.com");

        assertThat(service.enviarRechazoSolicitud(solicitudRechazada())).isTrue();

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage correo = captor.getValue();
        assertThat(correo.getTo()).containsExactly("contacto@electricanorte.cl");
        assertThat(correo.getSubject()).isEqualTo("Induztek - Revisamos tu solicitud de cuenta");
        assertThat(correo.getText()).contains("Hola Ana Rojas", "Eléctrica Norte SpA", "76.543.210-3",
                "Motivo: El RUT no coincide con la razón social");
    }

    @Test
    @DisplayName("Sin cuenta de correo configurada, el rechazo no intenta enviar y devuelve falso")
    void enviarRechazoSolicitudSinCorreoConfigurado() {
        CorreoService service = new CorreoService(mailSender, "cuentas@induztek.cl", "");

        assertThat(service.enviarRechazoSolicitud(solicitudRechazada())).isFalse();
        verifyNoInteractions(mailSender);
    }

    @Test
    @DisplayName("Si falla el envío del rechazo, el servicio devuelve falso sin lanzar error")
    void enviarRechazoSolicitudConFallo() {
        CorreoService service = new CorreoService(mailSender, "cuentas@induztek.cl", "induztekapp@gmail.com");
        doThrow(new MailSendException("Gmail rechazó la conexión"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        assertThat(service.enviarRechazoSolicitud(solicitudRechazada())).isFalse();
    }

    private SolicitudCuenta solicitudRechazada() {
        SolicitudCuenta solicitud = new SolicitudCuenta();
        solicitud.setId(7L);
        solicitud.setRut("76.543.210-3");
        solicitud.setRazonSocial("Eléctrica Norte SpA");
        solicitud.setContactoNombre("Ana Rojas");
        solicitud.setCorreo("contacto@electricanorte.cl");
        solicitud.setMotivoRechazo("El RUT no coincide con la razón social");
        return solicitud;
    }
}
