package com.pedro.asociaciones.model;

/**
 * Una entidad gestionada por la aplicacion: una asociacion festera concreta
 * o un club deportivo concreto. La aplicacion arranca con una sola, pero el
 * modelo admite varias desde el primer dia (multi-entidad).
 */
public class Entidad {
    private Integer id;
    private String nombre;
    private int tipoEntidadId;
    private Integer subtipoEntidadId;
    private String cif;
    private String direccion;
    private String localidad;
    private String provincia;
    private boolean activa = true;

    public Entidad() {
    }

    public Entidad(String nombre, int tipoEntidadId, Integer subtipoEntidadId) {
        this.nombre = nombre;
        this.tipoEntidadId = tipoEntidadId;
        this.subtipoEntidadId = subtipoEntidadId;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public int getTipoEntidadId() {
        return tipoEntidadId;
    }

    public void setTipoEntidadId(int tipoEntidadId) {
        this.tipoEntidadId = tipoEntidadId;
    }

    public Integer getSubtipoEntidadId() {
        return subtipoEntidadId;
    }

    public void setSubtipoEntidadId(Integer subtipoEntidadId) {
        this.subtipoEntidadId = subtipoEntidadId;
    }

    public String getCif() {
        return cif;
    }

    public void setCif(String cif) {
        this.cif = cif;
    }

    public String getDireccion() {
        return direccion;
    }

    public void setDireccion(String direccion) {
        this.direccion = direccion;
    }

    public String getLocalidad() {
        return localidad;
    }

    public void setLocalidad(String localidad) {
        this.localidad = localidad;
    }

    public String getProvincia() {
        return provincia;
    }

    public void setProvincia(String provincia) {
        this.provincia = provincia;
    }

    public boolean isActiva() {
        return activa;
    }

    public void setActiva(boolean activa) {
        this.activa = activa;
    }

    @Override
    public String toString() {
        return nombre;
    }
}
