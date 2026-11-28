CREATE TABLE IF NOT EXISTS questao (
    id BIGSERIAL PRIMARY KEY,
    trilha_id BIGINT NOT NULL REFERENCES trilha(id),
    enunciado VARCHAR(1000) NOT NULL,
    alternativa_a VARCHAR(255),
    alternativa_b VARCHAR(255),
    alternativa_c VARCHAR(255),
    resposta_correta VARCHAR(255) NOT NULL,
    pontos INTEGER
);

CREATE TABLE IF NOT EXISTS resposta (
    id BIGSERIAL PRIMARY KEY,
    aluno_id BIGINT NOT NULL REFERENCES aluno(id),
    questao_id BIGINT NOT NULL REFERENCES questao(id),
    alternativa_escolhida VARCHAR(255),
    acertou BOOLEAN NOT NULL
);