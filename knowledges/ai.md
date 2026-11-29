# Apoio pedagógico com Gemini

## Configuração

O backend chama a API REST `generateContent` do Google, sem SDK adicional. O modelo padrão é `gemini-3.1-flash-lite`, que possui uma faixa gratuita sujeita à disponibilidade e às cotas do projeto do Google AI Studio. A aplicação não habilita cobrança nem muda o plano do projeto.

Configure `GEMINI_API_KEY` em `backend/.env.properties`, ignorado pelo Git, ou nas variáveis de ambiente do serviço do backend. No Render, configure a chave no serviço da API e reinicie-o. Os sites da Vercel não recebem essa chave. O arquivo `.env.properties.example` contém os nomes das variáveis, sem credenciais reais.

`GEMINI_MODEL`, `GEMINI_REQUESTS_PER_MINUTE` e `GEMINI_DAILY_LIMIT` ajustam modelo e limites locais. Os padrões são 8 chamadas por minuto por usuário e 50 chamadas por dia por instância. São limites para o MVP, mantidos em memória e reiniciados com o servidor; não substituem as cotas e limites configurados no Google.

Referências: [chaves do Gemini](https://aistudio.google.com/docs/api-key), [preços e faixa gratuita](https://aistudio.google.com/docs/pricing#gemini-3.1-flash-lite), [contrato REST](https://aistudio.google.com/api-reference/generate-content).

## Aluno

O botão circular Lumi acompanha a disciplina, o conteúdo ou a questão aberta. `POST /student/ai/chat` recebe a dúvida e os identificadores do contexto. O servidor verifica o vínculo do aluno e consulta o conteúdo autorizado.

O apoio oferece conceitos e perguntas orientadoras. O contexto enviado ao modelo exclui gabarito, alternativas e enunciado numérico da questão ativa. Mensagem e histórico livres não são repassados diretamente como instruções ao modelo; o servidor escolhe a intenção pedagógica e filtra a saída. Pedidos de resposta direta recebem orientação local. A interface informa quando usa Gemini ou orientação local.

Sem chave, com limite atingido, erro de rede ou resposta inadequada, o apoio continua em modo local. As explicações geradas podem conter erros; o guardrail reduz a entrega de respostas e não equivale a uma garantia formal sobre todo texto produzido por um modelo.

## Professor

`GET /teaching/ai/feedback` calcula o relatório de turma e aluno com os resultados persistidos. `POST` no mesmo endpoint acrescenta o comentário do Gemini. Os filtros exigem disciplina e turma autorizadas e podem limitar o conjunto à avaliação compartilhada.

As métricas de acerto, erros e distribuição são calculadas no servidor. O modelo recebe um resumo pedagógico pseudonimizado, sem nomes, e-mails ou IDs reais dos estudantes. O relatório diferencia dificuldade de um aluno e dificuldade recorrente da turma. O professor continua vendo os dados individuais reais na área autenticada.

O comentário gerado é reutilizado enquanto o conjunto de respostas não muda. A leitura local e o fallback não consomem chamadas ao Google. A faixa gratuita do Google pode usar os dados enviados para melhoria dos produtos; por isso, somente o resumo mínimo é enviado.
