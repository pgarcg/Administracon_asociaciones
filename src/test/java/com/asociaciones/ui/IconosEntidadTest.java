package com.asociaciones.ui;

import com.asociaciones.model.TipoEntidadCodigo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IconosEntidadTest {

    @Test
    void eligeIconoPorSubtipo() {
        assertEquals("futbol", IconosEntidad.clave(TipoEntidadCodigo.DEPORTIVA, "Fútbol sala"));
        assertEquals("baloncesto", IconosEntidad.clave(TipoEntidadCodigo.DEPORTIVA, "Baloncesto"));
        assertEquals("ajedrez", IconosEntidad.clave(TipoEntidadCodigo.DEPORTIVA, "Club de Ajedrez"));
        assertEquals("clave", IconosEntidad.clave(TipoEntidadCodigo.MUSICAL, "Banda de música"));
        assertEquals("flauta", IconosEntidad.clave(TipoEntidadCodigo.MUSICAL, "Escuela de musica"));
        assertEquals("flauta", IconosEntidad.clave(TipoEntidadCodigo.MUSICAL, "Dolçaina i tabal"));
        assertEquals("cruz", IconosEntidad.clave(TipoEntidadCodigo.FESTERA, "Clavaria"));
        assertEquals("llama", IconosEntidad.clave(TipoEntidadCodigo.FESTERA, "Falla"));
        assertEquals("toro", IconosEntidad.clave(TipoEntidadCodigo.FESTERA, "Peña taurina"));
    }

    @Test
    void siNoReconoceElSubtipoUsaElTipo() {
        assertEquals("trofeo", IconosEntidad.clave(TipoEntidadCodigo.DEPORTIVA, "Otro deporte"));
        assertEquals("fiesta", IconosEntidad.clave(TipoEntidadCodigo.FESTERA, null));
        assertEquals("cruz", IconosEntidad.clave(TipoEntidadCodigo.RELIGIOSA, "Otra"));
        assertEquals("clave", IconosEntidad.clave(TipoEntidadCodigo.MUSICAL, "Otra"));
        assertEquals("sede", IconosEntidad.clave(null, null));
    }
}
