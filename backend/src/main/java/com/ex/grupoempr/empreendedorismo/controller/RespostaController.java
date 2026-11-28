package com.ex.grupoempr.empreendedorismo.controller;

import com.ex.grupoempr.empreendedorismo.model.Resposta;
import com.ex.grupoempr.empreendedorismo.repository.AlunoRepository;
import com.ex.grupoempr.empreendedorismo.repository.QuestaoRepository;
import com.ex.grupoempr.empreendedorismo.repository.RespostaRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/respostas")
public class RespostaController {

    public record NovaResposta(Long alunoId, Long questaoId, String alternativa) {}

    private final RespostaRepository respostaRepository;
    private final AlunoRepository alunoRepository;
    private final QuestaoRepository questaoRepository;

    public RespostaController(RespostaRepository respostaRepository,
                              AlunoRepository alunoRepository,
                              QuestaoRepository questaoRepository) {
        this.respostaRepository = respostaRepository;
        this.alunoRepository = alunoRepository;
        this.questaoRepository = questaoRepository;
    }

    @PostMapping
    public ResponseEntity<?> responder(@RequestBody NovaResposta dto) {
        var aluno = alunoRepository.findById(dto.alunoId()).orElse(null);
        var questao = questaoRepository.findById(dto.questaoId()).orElse(null);
        if (aluno == null || questao == null)
            return ResponseEntity.badRequest().body("Aluno ou questão não encontrados");
        if (respostaRepository.existsByAlunoIdAndQuestaoId(aluno.getId(), questao.getId()))
            return ResponseEntity.badRequest().body("Esta questão já foi respondida");

        String escolhida = dto.alternativa() == null ? "" : dto.alternativa().toUpperCase();
        boolean acertou = escolhida.equals(questao.getRespostaCorreta());

        Resposta r = new Resposta();
        r.setAluno(aluno);
        r.setQuestao(questao);
        r.setAlternativaEscolhida(escolhida);
        r.setAcertou(acertou);
        respostaRepository.save(r);

        if (acertou) {
            aluno.setPontos(aluno.getPontos() + questao.getPontos());
            alunoRepository.save(aluno);
        }
        return ResponseEntity.ok(Map.of("acertou", acertou, "pontosDaQuestao", questao.getPontos()));
    }
}