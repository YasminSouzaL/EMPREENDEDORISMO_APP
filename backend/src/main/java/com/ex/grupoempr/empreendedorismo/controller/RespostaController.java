package com.ex.grupoempr.empreendedorismo.controller;

import com.ex.grupoempr.empreendedorismo.model.Resposta;
import com.ex.grupoempr.empreendedorismo.portal.PortalAuthService;
import com.ex.grupoempr.empreendedorismo.repository.AlunoRepository;
import com.ex.grupoempr.empreendedorismo.repository.QuestaoRepository;
import com.ex.grupoempr.empreendedorismo.repository.RespostaRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Respostas dos alunos às questões da trilha: corrige no servidor e soma os pontos de quem acertou. */
@RestController
@RequestMapping("/respostas")
public class RespostaController {

    public record NovaResposta(Long alunoId, Long questaoId, String alternativa) {}

    private final RespostaRepository respostaRepository;
    private final AlunoRepository alunoRepository;
    private final QuestaoRepository questaoRepository;
    private final PortalAuthService auth;
    private final JdbcTemplate db;

    public RespostaController(RespostaRepository respostaRepository,
                              AlunoRepository alunoRepository,
                              QuestaoRepository questaoRepository,
                              PortalAuthService auth,
                              JdbcTemplate db) {
        this.respostaRepository = respostaRepository;
        this.alunoRepository = alunoRepository;
        this.questaoRepository = questaoRepository;
        this.auth = auth;
        this.db = db;
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> responder(@RequestHeader(value = "Authorization", required = false) String token,
                                       @RequestBody NovaResposta dto) {
        var actor = auth.require(token);
        if (dto.alunoId() == null || dto.questaoId() == null)
            return ResponseEntity.badRequest().body("Aluno ou questão não encontrados");
        var aluno = alunoRepository.findById(dto.alunoId()).orElse(null);
        var questao = questaoRepository.findById(dto.questaoId()).orElse(null);
        if (aluno == null || questao == null)
            return ResponseEntity.badRequest().body("Aluno ou questão não encontrados");

        // Só o próprio aluno responde por si: ninguém envia respostas ou pontos em nome de outro.
        if (!"student".equals(actor.role()) || !auth.studentIds(actor).contains(aluno.getId()))
            throw PortalAuthService.denied(HttpStatus.FORBIDDEN, "Você só pode responder pelo seu próprio cadastro.");
        if (aluno.getTrilha() == null || !aluno.getTrilha().getId().equals(questao.getTrilha().getId()))
            return ResponseEntity.badRequest().body("Esta questão não pertence à sua trilha");

        String escolhida = dto.alternativa() == null ? "" : dto.alternativa().toUpperCase();
        if (!List.of("A", "B", "C").contains(escolhida))
            return ResponseEntity.badRequest().body("A alternativa deve ser A, B ou C");
        if (respostaRepository.existsByAlunoIdAndQuestaoId(aluno.getId(), questao.getId()))
            return ResponseEntity.badRequest().body("Esta questão já foi respondida");

        boolean acertou = escolhida.equals(questao.getRespostaCorreta());
        int pontos = questao.getPontos() == null ? 0 : questao.getPontos();

        Resposta r = new Resposta();
        r.setAluno(aluno);
        r.setQuestao(questao);
        r.setAlternativaEscolhida(escolhida);
        r.setAcertou(acertou);
        respostaRepository.save(r);

        // Soma direto no banco para não perder pontos se duas respostas chegarem ao mesmo tempo.
        if (acertou) db.update("UPDATE aluno SET pontos = COALESCE(pontos, 0) + ? WHERE id = ?", pontos, aluno.getId());
        return ResponseEntity.ok(Map.of("acertou", acertou, "pontosDaQuestao", pontos));
    }

    /** Envio duplicado simultâneo: o índice único recusa o segundo e nada é pontuado duas vezes. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<String> duplicada() {
        return ResponseEntity.badRequest().body("Esta questão já foi respondida");
    }
}
