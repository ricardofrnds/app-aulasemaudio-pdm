package com.example.aulasemaudio;

public class Aula {

    private final String titulo;
    private final int recurso;

    public Aula(String titulo, int recurso) {
        this.titulo = titulo;
        this.recurso = recurso;
    }

    public String getTitulo() {
        return titulo;
    }

    public int getRecurso() {
        return recurso;
    }
}