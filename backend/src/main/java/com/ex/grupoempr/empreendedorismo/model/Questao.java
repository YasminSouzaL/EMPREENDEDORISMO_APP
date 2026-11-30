package com.ex.grupoempr.empreendedorismo.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;

@Entity
public class Questao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "trilha_id")
    private Trilha trilha;

    @Column(nullable = false, length = 1000)
    private String enunciado;

    @Column(name = "alternativa_a")
    private String alternativaA;
    @Column(name = "alternativa_b")
    private String alternativaB;
    @Column(name = "alternativa_c")
    private String alternativaC;

    // "A", "B" ou "C". WRITE_ONLY: o aluno nunca recebe o gabarito no JSON
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Column(nullable = false)
    private String respostaCorreta;

    private Integer pontos = 10;

    public Questao() {}

    public Long getId() { return id; }
    public Trilha getTrilha() { return trilha; }
    public void setTrilha(Trilha trilha) { this.trilha = trilha; }
    public String getEnunciado() { return enunciado; }
    public void setEnunciado(String enunciado) { this.enunciado = enunciado; }
    public String getAlternativaA() { return alternativaA; }
    public void setAlternativaA(String v) { this.alternativaA = v; }
    public String getAlternativaB() { return alternativaB; }
    public void setAlternativaB(String v) { this.alternativaB = v; }
    public String getAlternativaC() { return alternativaC; }
    public void setAlternativaC(String v) { this.alternativaC = v; }
    public String getRespostaCorreta() { return respostaCorreta; }
    public void setRespostaCorreta(String v) { this.respostaCorreta = v; }
    public Integer getPontos() { return pontos; }
    public void setPontos(Integer pontos) { this.pontos = pontos; }
}