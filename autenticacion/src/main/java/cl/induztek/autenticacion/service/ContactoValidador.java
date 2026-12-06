package cl.induztek.autenticacion.service;

import java.util.regex.Pattern;

public final class ContactoValidador {

    private static final Pattern FORMATO_CORREO =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$");
    private static final Pattern FORMATO_RAZON_SOCIAL = Pattern.compile("[\\p{L}\\p{Nd} .,&'-]+");
    private static final Pattern FORMATO_NOMBRE_COMPLETO = Pattern.compile("\\p{L}+(?: \\p{L}+)*");

    private ContactoValidador() {
    }

    public static boolean esCorreoValido(String correo) {
        if (correo == null) {
            return false;
        }
        String limpio = correo.trim();
        if (!FORMATO_CORREO.matcher(limpio).matches()) {
            return false;
        }
        String usuario = limpio.substring(0, limpio.indexOf('@'));
        String dominio = limpio.substring(limpio.indexOf('@') + 1, limpio.lastIndexOf('.'));
        return tieneLetra(usuario) && tieneLetra(dominio);
    }

    public static boolean esTelefonoValido(String telefono) {
        if (telefono == null) {
            return false;
        }
        String digitos = telefono.replaceAll("\\D", "");
        String numero = digitos.length() == 11 && digitos.startsWith("56") ? digitos.substring(2) : digitos;
        if (numero.length() != 9) {
            return false;
        }
        char primero = numero.charAt(0);
        if (primero < '2' || primero > '9') {
            return false;
        }
        return !numero.chars().allMatch(c -> c == primero);
    }

    public static boolean esNombreValido(String nombre) {
        if (nombre == null) {
            return false;
        }
        String limpio = nombre.trim();
        return limpio.length() >= 2 && limpio.length() <= 30 && limpio.chars().allMatch(Character::isLetter);
    }

    public static boolean esRazonSocialValida(String texto) {
        if (texto == null) {
            return false;
        }
        String limpio = texto.trim();
        return limpio.length() >= 2 && limpio.length() <= 150
                && FORMATO_RAZON_SOCIAL.matcher(limpio).matches() && tieneLetra(limpio);
    }

    public static boolean esNombreCompletoValido(String texto) {
        if (texto == null) {
            return false;
        }
        String limpio = texto.trim();
        return limpio.length() >= 2 && limpio.length() <= 60 && FORMATO_NOMBRE_COMPLETO.matcher(limpio).matches();
    }

    private static boolean tieneLetra(String texto) {
        return texto.codePoints().anyMatch(Character::isLetter);
    }
}
