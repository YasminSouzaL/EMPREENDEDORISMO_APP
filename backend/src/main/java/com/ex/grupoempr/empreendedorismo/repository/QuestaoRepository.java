package com.ex.grupoempr.empreendedorismo.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ex.grupoempr.empreendedorismo.model.Questao;

public interface QuestaoRepository extends JpaRepository<Questao, Long> {
    List<Questao> findByTrilhaIdOrderByIdAsc(Long trilhaId);
}
