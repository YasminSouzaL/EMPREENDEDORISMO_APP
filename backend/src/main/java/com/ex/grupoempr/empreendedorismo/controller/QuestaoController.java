package com.ex.grupoempr.empreendedorismo.controller;

import com.ex.grupoempr.empreendedorismo.model.Questao;
import com.ex.grupoempr.empreendedorismo.portal.PortalAuthService;
import com.ex.grupoempr.empreendedorismo.repository.AlunoRepository;
import com.ex.grupoempr.empreendedorismo.repository.QuestaoRepository;
import com.ex.grupoempr.empreendedorismo.repository.TrilhaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

/** Questões das trilhas: o professor cria, o aluno lê as da própria trilha (sem o gabarito). */
@RestController
@RequestMapping("/questoes")
public class QuestaoController {

    public record NovaQuestao(Long trilhaId, String enunciado, String a, String b, String c,
                              String correta, Integer pontos) {}

    private final QuestaoRepository questaoRepository;
    private final TrilhaRepository trilhaRepository;
    private final AlunoRepository alunoRepository;
    private final PortalAuthService auth;

    public QuestaoController(QuestaoRepository questaoRepository, TrilhaRepository trilhaRepository,
                             AlunoRepository alunoRepository, PortalAuthService auth) {
        this.questaoRepository = questaoRepository;
        this.trilhaRepository = trilhaRepository;
        this.alunoRepository = alunoRepository;
        this.auth = auth;
    }

    private static boolean vazio(String texto) { return texto == null || texto.isBlank(); }

    @PostMapping
    public ResponseEntity<?> criar(@RequestHeader(value = "Authorization", required = false) String token,
                                   @RequestBody NovaQuestao dto) {
        var actor = auth.require(token);
        if (!Set.of("admin", "director", "teacher").contains(actor.role()))
            throw PortalAuthService.denied(HttpStatus.FORBIDDEN, "Somente a equipe docente cria questões.");
        if (dto.trilhaId() == null) return ResponseEntity.badRequest().body("Informe a trilha");
        var trilha = trilhaRepository.findById(dto.trilhaId()).orElse(null);
        if (trilha == null) return ResponseEntity.badRequest().body("Trilha não encontrada");
        if (vazio(dto.enunciado()) || dto.enunciado().length() > 1000)
            return ResponseEntity.badRequest().body("O enunciado é obrigatório (até 1000 caracteres)");
        if (vazio(dto.a()) || vazio(dto.b()) || vazio(dto.c()))
            return ResponseEntity.badRequest().body("Informe as alternativas A, B e C");
        String correta = dto.correta() == null ? "" : dto.correta().toUpperCase();
        if (!List.of("A", "B", "C").contains(correta))
            return ResponseEntity.badRequest().body("A resposta correta deve ser A, B ou C");
        if (dto.pontos() != null && (dto.pontos() < 0 || dto.pontos() > 1000))
            return ResponseEntity.badRequest().body("Os pontos devem ficar entre 0 e 1000");

        Questao q = new Questao();
        q.setTrilha(trilha);
        q.setEnunciado(dto.enunciado());
        q.setAlternativaA(dto.a());
        q.setAlternativaB(dto.b());
        q.setAlternativaC(dto.c());
        q.setRespostaCorreta(correta);
        if (dto.pontos() != null) q.setPontos(dto.pontos());
        return ResponseEntity.ok(questaoRepository.save(q));
    }

    @GetMapping
    public List<Questao> listar(@RequestHeader(value = "Authorization", required = false) String token,
                                @RequestParam Long trilhaId) {
        var actor = auth.require(token);
        if (Set.of("student", "parent").contains(actor.role())) {
            boolean propria = alunoRepository.findAllById(auth.studentIds(actor)).stream()
                    .anyMatch(aluno -> aluno.getTrilha() != null && trilhaId.equals(aluno.getTrilha().getId()));
            if (!propria) throw PortalAuthService.denied(HttpStatus.FORBIDDEN, "Esta trilha não está vinculada ao seu cadastro.");
        } else {
            auth.requireStaff(actor);
        }
        return questaoRepository.findByTrilhaIdOrderByIdAsc(trilhaId);
    }
}
