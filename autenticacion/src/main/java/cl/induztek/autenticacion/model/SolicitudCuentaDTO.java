package cl.induztek.autenticacion.model;

public record SolicitudCuentaDTO(
        Long idSolicitud,
        String rut,
        String razonSocial,
        String giro,
        String contactoNombre,
        String contactoCargo,
        String telefono,
        String correo,
        String motivo,
        String estado,
        String fechaSolicitud) {
}
