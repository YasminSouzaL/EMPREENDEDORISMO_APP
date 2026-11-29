# Consolidação na main

A referência de desenvolvimento e publicação passa a ser `main`, com os dois sites em `frontend/admin` e `frontend/student` e uma única API em `backend`.

## Comparação das versões encontradas

| Branch remota | Referência examinada | Situação antes da consolidação |
| --- | --- | --- |
| `main` | `ce66e19` | Alterações mais recentes em login e modelos relacionais, mas sem o site separado do aluno. Autenticação mantinha sessões em memória e contratos paralelos. |
| `feat/portal-enigma` | `c8a843e` | Frontend mais completo, com administrativo e aluno, aprendizagem, atividades, sessões persistidas e ranking. |
| `teste/merge-auth-bank` | `13d8267` | Questões, respostas e relatórios em desenvolvimento, com duplicações de autenticação e rotas sem o mesmo isolamento escolar. Continha migrations históricas já aplicadas no Neon. |
| `feature/ufv-sso-superadmin` | `58324d8` | Base de autenticação e banco anterior; o nome da branch não corresponde a uma implementação completa de SSO institucional. |

## Decisões

- A integração parte da `main` remota e incorpora o histórico de `feat/portal-enigma`, preservando os dois frontends completos.
- Os modelos e dados legados são compatibilizados. O login legado é convertido para o contrato persistido do portal após validar as credenciais; não há dois controladores disputando `/auth/login`.
- Questões, respostas e feedback usam os contratos de aprendizagem do portal. Código experimental incompatível não é importado apenas por ser mais recente.
- V1 e V2 do portal permanecem intactas. V3 e V4 históricas do PostgreSQL são preservadas com os checksums aplicados no Neon. As novas compatibilizações entram em V5, com teste também em uma branch clonada do banco real.
- Os projetos Vercel continuam apontando para `frontend/admin` e `frontend/student`. Quando a conexão Git estiver disponível, configure `main` como branch de produção nos dois projetos e no serviço do Render.

Detalhes de compatibilidade do backend ficam em `backend/INTEGRATION.md`.
