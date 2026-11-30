# Enigma

Dois sites React independentes compartilham a API Spring:

- `frontend/admin`: Portal Enigma, para administração, professores e responsáveis.
- `frontend/student`: ava.enigma, para atividades e conquistas dos estudantes.
- `backend`: autenticação, vínculos escolares, aprendizagem e gamificação.

## Executar os sites

Use Node.js 22.12+ e instale as dependências na raiz dos workspaces:

```powershell
cd frontend
npm ci
npm run dev:admin
```

Em outro terminal, no mesmo diretório, execute `npm run dev:student`. Os endereços padrão são `http://localhost:5173` e `http://localhost:5174`. O administrativo oferece acesso de visitante com conteúdo ilustrativo. As áreas autenticadas precisam da API.

`npm run build` em `frontend` valida e compila os dois sites. Os artefatos ficam em `admin/dist` e `student/dist`.

Cada site usa `VITE_API_BASE_URL` quando a API está em outro endereço. Durante o desenvolvimento, `VITE_API_PROXY_TARGET` configura o destino do proxy `/api` (por padrão `http://localhost:8080`); use `http://localhost:8081` se a porta 8080 estiver ocupada. `VITE_STUDENT_URL` no administrativo e `VITE_ADMIN_URL` no estudante configuram os links entre os sites. Nunca coloque credenciais do banco em variáveis `VITE_*`.

## Início rápido (local)

Com JDK 17+ e Node.js 22.12+ instalados, na pasta `frontend` execute `npm run dev:local` (ou `node scripts/dev-local.mjs` na raiz). O comando sobe o backend com H2 em memória e dados de demonstração e o site do estudante em `http://localhost:5174`. Use `-- --admin` para subir também o administrativo. As contas `aluno@`, `professor@` e `admin@demo.enigma` usam a senha `enigma123`, ou o valor de `ENIGMA_DEMO_PASSWORD` se definido. A primeira execução baixa dependências e demora alguns minutos. Ctrl+C encerra tudo. No Windows, se `java -version` mostrar a versão 8 (1.8) mesmo após instalar o JDK 21, o Java antigo está na frente no `Path`: defina `JAVA_HOME` com a pasta do JDK (por exemplo `C:\Program Files\Eclipse Adoptium\jdk-21...`), coloque `%JAVA_HOME%\bin` no topo do `Path` e abra um terminal novo. Se o PowerShell bloquear o `npm` (scripts desabilitados), rode `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`. Com tudo no ar, `node scripts/verify-trilha.mjs` testa o fluxo de trilhas do aluno (login, questões, resposta e pontos).

## Backend

Use JDK 17+ e Maven. Execute `mvn spring-boot:run` em `backend`. Sem configuração externa, a aplicação usa H2 em memória para desenvolvimento. Para Neon, configure `ENIGMA_DATABASE_URL` (JDBC), `ENIGMA_DATABASE_USER` e `ENIGMA_DATABASE_PASSWORD` no ambiente ou em `backend/.env.properties`, que é ignorado pelo Git. Configure também `ENIGMA_CORS_ORIGINS` com as origens dos dois sites. Um scheduler executa a cada quatro minutos uma consulta somente de leitura na tabela de alunos para manter o banco ativo sem alterar registros.

As migrations estão em `backend/src/main/resources/db/migration`. A inicialização com Flyway aplica migrations no banco configurado. Não aponte para outra aplicação ou banco sem revisar as migrations.

## Interface e acervo

Cada site possui apenas `colors.css` e `global.css` em `src/styles`. As cores usam primitivas numeradas e tokens semânticos. O tema escuro é persistido por site. O layout administrativo é compartilhado pelos cargos; o estudante acessa outro site.

O acervo coletado contém exatamente 500 questões públicas do ENEM: 250 de matemática, 180 de linguagens e 70 de ciências da natureza. Fontes, nível, imagens e gabaritos acompanham cada registro em `backend/src/main/resources/questions/enem-500.json`. Questões importadas ficam em rascunho para revisão docente; ENEM não é classificado automaticamente como conteúdo do 8º/9º ano.

## Limites e validação

Agenda, rascunhos antigos e identidade escolar ainda têm armazenamento local. O catálogo de disciplinas e horários é ilustrativo. Conteúdos e avaliações publicados usam a API. O Learning Analytics calcula métricas no servidor e pode acrescentar interpretação do Gemini, com fallback local. O agendador de extras exige o backend em execução.

A revisão visual cobre desktop, celular de 390 px, temas claro/escuro e dados fictícios para os estados autenticados. Isso não substitui testes de autorização e persistência ponta a ponta no Neon. Consulte o estado de integração em `knowledges/integracao.md` antes de publicar em produção.

As convenções do projeto ficam em `AGENTS.md` e `knowledges/`.

## MVP para apresentação

O aluno encontra uma jornada com disciplinas, conteúdos do professor, atividades, simulados e quizzes. Cada publicação entrega o mesmo conjunto ordenado de questões à turma inteira, com um identificador de avaliação compartilhado. As respostas ficam no backend e alimentam o Learning Analytics e o ranking.

Os alunos criam e escolhem suas equipes. O professor define o limite de integrantes, sempre de pelo menos dois. Uma equipe com apenas um integrante aguarda um parceiro e não compete. O ranking mostra posições e elos coloridos; notas e médias exatas de colegas não são enviadas ao aluno. A nota individual é `10 × acertos / questões respondidas` na disciplina e turma. A média do grupo é calculada no servidor, e somente o professor pode consultar os dados individuais completos.

No administrativo, publique conteúdos e questões aprovadas em **Atividades**. O Learning Analytics permite selecionar aluno, disciplina e avaliação, identificar dificuldades individuais ou da turma e consultar recomendações. Os indicadores são locais e permanecem disponíveis sem IA. Com `GEMINI_API_KEY` configurada no backend, a interpretação usa Gemini e cache por conjunto de respostas.

O chat Lumi fica no canto inferior direito do site do estudante e acompanha o conteúdo ou a questão atual. Ele explica conceitos e propõe caminhos, com restrições no servidor para não encaminhar gabaritos ao modelo ou retornar respostas diretas. Configuração, limites de cota e comportamento de fallback: [knowledges/ai.md](knowledges/ai.md).

Para preparar dados fictícios em um banco de demonstração, configure `ENIGMA_DEMO_ENABLED=true` e `ENIGMA_DEMO_PASSWORD` com uma senha de pelo menos oito caracteres antes de iniciar o backend. Serão criadas as contas `admin@demo.enigma`, `professor@demo.enigma` e `aluno@demo.enigma`, todas com a senha informada. O seed não reseta uma escola já criada. A demonstração fica desabilitada por padrão.

O teste integrado `scripts/verify-mvp.mjs` usa essa escola e publica um simulado adicional. Com o backend em execução e `ENIGMA_DEMO_PASSWORD` definido, execute `node scripts/verify-mvp.mjs` na raiz. Para outra API de teste, configure `ENIGMA_TEST_API_BASE`. `ENIGMA_VERIFY_GEMINI=1` também testa duas chamadas reais curtas e o cache do relatório. Execute em banco de demonstração.

A branch padrão é `main`. A comparação das versões e as decisões de consolidação estão em [knowledges/branches.md](knowledges/branches.md).

Configuração de publicação e variáveis dos dois sites: [knowledges/deploy.md](knowledges/deploy.md).
