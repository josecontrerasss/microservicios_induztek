package cl.induztek.autenticacion.model;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SolicitudCuentaCrearDTO {

    @NotBlank(message = "El RUT es obligatorio")
    @Size(max = 12, message = "El RUT no debe superar 12 caracteres")
    private String rut;

    @NotBlank(message = "La razón social es obligatoria")
    @Size(max = 150, message = "La razón social no debe superar 150 caracteres")
    private String razonSocial;

    @Size(max = 150, message = "El giro no debe superar 150 caracteres")
    private String giro;

    @NotBlank(message = "El nombre de contacto es obligatorio")
    @Size(max = 60, message = "El nombre de contacto no debe superar 60 caracteres")
    private String contactoNombre;

    @Size(max = 60, message = "El cargo de contacto no debe superar 60 caracteres")
    private String contactoCargo;

    @NotBlank(message = "El teléfono es obligatorio")
    @Size(max = 20, message = "El teléfono no debe superar 20 caracteres")
    private String telefono;

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo debe ser válido")
    @Size(max = 255, message = "El correo no debe superar 255 caracteres")
    private String correo;

    @NotBlank(message = "El motivo es obligatorio")
    @Size(min = 10, max = 500, message = "El motivo debe tener entre 10 y 500 caracteres")
    private String motivo;
}
