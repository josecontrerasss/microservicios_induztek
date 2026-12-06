package cl.induztek.autenticacion.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RechazoSolicitudDTO {

    @NotBlank(message = "El motivo del rechazo es obligatorio")
    @Size(min = 5, max = 255, message = "El motivo del rechazo debe tener entre 5 y 255 caracteres")
    private String motivo;
}
