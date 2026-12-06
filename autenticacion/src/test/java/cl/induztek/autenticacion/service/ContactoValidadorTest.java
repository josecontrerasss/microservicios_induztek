package cl.induztek.autenticacion.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ContactoValidadorTest {

    @Test
    @DisplayName("Un correo con letras en el usuario y en el dominio es válido")
    void correoNormalEsValido() {
        assertThat(ContactoValidador.esCorreoValido("contacto@mineranorte.cl")).isTrue();
        assertThat(ContactoValidador.esCorreoValido("  juan.perez2@induztek.com  ")).isTrue();
    }

    @Test
    @DisplayName("Un correo con solo números antes del arroba es inválido")
    void correoSinLetrasEnUsuarioEsInvalido() {
        assertThat(ContactoValidador.esCorreoValido("1111@asdas.cl")).isFalse();
    }

    @Test
    @DisplayName("Un correo con dominio sin letras es inválido")
    void correoConDominioNumericoEsInvalido() {
        assertThat(ContactoValidador.esCorreoValido("juan@123.cl")).isFalse();
    }

    @Test
    @DisplayName("Un correo sin arroba, sin extensión o null es inválido")
    void correoMalFormadoEsInvalido() {
        assertThat(ContactoValidador.esCorreoValido("juan.induztek.cl")).isFalse();
        assertThat(ContactoValidador.esCorreoValido("juan@induztek")).isFalse();
        assertThat(ContactoValidador.esCorreoValido(null)).isFalse();
    }

    @Test
    @DisplayName("Un teléfono chileno de 9 dígitos, con o sin +56, es válido")
    void telefonoChilenoEsValido() {
        assertThat(ContactoValidador.esTelefonoValido("+56 9 1234 5678")).isTrue();
        assertThat(ContactoValidador.esTelefonoValido("912345678")).isTrue();
        assertThat(ContactoValidador.esTelefonoValido("221234567")).isTrue();
    }

    @Test
    @DisplayName("Un teléfono que no tiene 9 dígitos es inválido")
    void telefonoConLargoIncorrectoEsInvalido() {
        assertThat(ContactoValidador.esTelefonoValido("1111111")).isFalse();
        assertThat(ContactoValidador.esTelefonoValido("91234567890")).isFalse();
        assertThat(ContactoValidador.esTelefonoValido(null)).isFalse();
    }

    @Test
    @DisplayName("Un teléfono que parte en 0 o 1 o que repite el mismo dígito es inválido")
    void telefonoConInicioInvalidoORepetidoEsInvalido() {
        assertThat(ContactoValidador.esTelefonoValido("012345678")).isFalse();
        assertThat(ContactoValidador.esTelefonoValido("112345678")).isFalse();
        assertThat(ContactoValidador.esTelefonoValido("999999999")).isFalse();
    }

    @Test
    @DisplayName("Un nombre o apellido con solo letras, incluidas tildes, entre 2 y 30 es válido")
    void nombreConLetrasEsValido() {
        assertThat(ContactoValidador.esNombreValido("José")).isTrue();
        assertThat(ContactoValidador.esNombreValido("Muñoz")).isTrue();
    }

    @Test
    @DisplayName("Un nombre con números, espacios internos, de 1 letra o null es inválido")
    void nombreInvalido() {
        assertThat(ContactoValidador.esNombreValido("Pedro2")).isFalse();
        assertThat(ContactoValidador.esNombreValido("Juan Pablo")).isFalse();
        assertThat(ContactoValidador.esNombreValido("J")).isFalse();
        assertThat(ContactoValidador.esNombreValido("a".repeat(31))).isFalse();
        assertThat(ContactoValidador.esNombreValido(null)).isFalse();
    }

    @Test
    @DisplayName("La razón social admite letras, dígitos, espacios y los signos permitidos")
    void razonSocialValida() {
        assertThat(ContactoValidador.esRazonSocialValida("  Álvarez & O'Higgins, Servicios-2 S.A.  ")).isTrue();
        assertThat(ContactoValidador.esRazonSocialValida("A1")).isTrue();
        assertThat(ContactoValidador.esRazonSocialValida(" " + "A".repeat(150) + " ")).isTrue();
    }

    @Test
    @DisplayName("La razón social nula, sin letras, con símbolos no permitidos o de largo incorrecto es inválida")
    void razonSocialInvalida() {
        assertThat(ContactoValidador.esRazonSocialValida(null)).isFalse();
        assertThat(ContactoValidador.esRazonSocialValida("   ")).isFalse();
        assertThat(ContactoValidador.esRazonSocialValida("  123 & 456  ")).isFalse();
        assertThat(ContactoValidador.esRazonSocialValida("Empresa/Servicios")).isFalse();
        assertThat(ContactoValidador.esRazonSocialValida("Empresa\tServicios")).isFalse();
        assertThat(ContactoValidador.esRazonSocialValida(" A ")).isFalse();
        assertThat(ContactoValidador.esRazonSocialValida("A".repeat(151))).isFalse();
    }

    @Test
    @DisplayName("El nombre completo admite letras con tildes y espacios simples entre palabras")
    void nombreCompletoValido() {
        assertThat(ContactoValidador.esNombreCompletoValido("  María José Muñoz  ")).isTrue();
        assertThat(ContactoValidador.esNombreCompletoValido("Li")).isTrue();
        assertThat(ContactoValidador.esNombreCompletoValido(" " + "A".repeat(60) + " ")).isTrue();
    }

    @Test
    @DisplayName("El nombre completo nulo, con números, con espacios no simples o de largo incorrecto es inválido")
    void nombreCompletoInvalido() {
        assertThat(ContactoValidador.esNombreCompletoValido(null)).isFalse();
        assertThat(ContactoValidador.esNombreCompletoValido("   ")).isFalse();
        assertThat(ContactoValidador.esNombreCompletoValido("María 2")).isFalse();
        assertThat(ContactoValidador.esNombreCompletoValido("María-José")).isFalse();
        assertThat(ContactoValidador.esNombreCompletoValido("María  José")).isFalse();
        assertThat(ContactoValidador.esNombreCompletoValido("María\tJosé")).isFalse();
        assertThat(ContactoValidador.esNombreCompletoValido(" M ")).isFalse();
        assertThat(ContactoValidador.esNombreCompletoValido("A".repeat(61))).isFalse();
    }
}
