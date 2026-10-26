package com.asociaciones.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordUtilTest {

    @Test
    void mismaClaveGeneraHashesDistintosPorLaSal() {
        String a = PasswordUtil.hash("clave".toCharArray());
        String b = PasswordUtil.hash("clave".toCharArray());
        assertNotEquals(a, b);
        assertTrue(PasswordUtil.verificar("clave".toCharArray(), a));
        assertTrue(PasswordUtil.verificar("clave".toCharArray(), b));
    }

    @Test
    void formatoIteracionesSalHash() {
        String[] partes = PasswordUtil.hash("x".toCharArray()).split(":");
        assertEquals(3, partes.length);
        assertEquals("120000", partes[0]);
    }

    @Test
    void admiteAcentosEnyesYEmojis() {
        char[] clave = "contraseña-ñÁ€😀".toCharArray();
        String h = PasswordUtil.hash(clave);
        assertTrue(PasswordUtil.verificar(clave, h));
        assertFalse(PasswordUtil.verificar("contrasena-nAe".toCharArray(), h));
    }

    @Test
    void distingueMayusculasYEspacios() {
        String h = PasswordUtil.hash("Clave".toCharArray());
        assertFalse(PasswordUtil.verificar("clave".toCharArray(), h));
        assertFalse(PasswordUtil.verificar("Clave ".toCharArray(), h));
    }

    @Test
    void hashesCorruptosOAusentesNuncaLanzanExcepcionYDenieganAcceso() {
        char[] p = "clave".toCharArray();
        String[] malos = {null, "", "abc", "1:2", "1:2:3:4", "x:aa:bb", "120000:!!!:!!!",
                "0:AAAA:AAAA", "-5:AAAA:AAAA", "120000::", ":::", "120000:AAAA:"};
        for (String malo : malos) {
            assertFalse(PasswordUtil.verificar(p, malo), "Debe denegar: " + malo);
        }
    }

    @Test
    void hashTruncadoOModificadoNoVerifica() {
        String h = PasswordUtil.hash("clave".toCharArray());
        assertFalse(PasswordUtil.verificar("clave".toCharArray(), h.substring(0, h.length() - 4)));
        String[] p = h.split(":");
        String otraSal = p[0] + ":" + PasswordUtil.hash("z".toCharArray()).split(":")[1] + ":" + p[2];
        assertFalse(PasswordUtil.verificar("clave".toCharArray(), otraSal));
    }

    @Test
    void contraseñaVaciaNoVerificaContraUnaNoVacia() {
        String h = PasswordUtil.hash("clave".toCharArray());
        assertFalse(PasswordUtil.verificar(new char[0], h));
    }
}
