package com.ex.grupoempr.empreendedorismo.model;

import jakarta.persistence.*;

@Entity
public class Resposta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "aluno_id")
    private Aluno aluno;

    @ManyToOne(optional = false)
    @JoinColumn(name = "questao_id")
    private Questao questao;

    private String alternativaEscolhida;
    private boolean acertou;

    public Resposta() {}

    public Long getId() { return id; }
    public Aluno getAluno() { return aluno; }
    public void setAluno(Aluno aluno) { this.aluno = aluno; }
    public Questao getQuestao() { return questao; }
    public void setQuestao(Questao questao) { this.questao = questao; }
    public String getAlternativaEscolhida() { return alternativaEscolhida; }
    public void setAlternativaEscolhida(String v) { this.alternativaEscolhida = v; }
    public boolean isAcertou() { return acertou; }
    public void setAcertou(boolean acertou) { this.acertou = acertou; }
}