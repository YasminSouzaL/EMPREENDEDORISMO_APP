#!/usr/bin/env node
// Teste rápido do fluxo de trilhas contra o backend local (precisa do `npm run dev:local` ou do backend com demonstração).
// Uso: node scripts/verify-trilha.mjs   (senha: ENIGMA_DEMO_PASSWORD, padrão enigma123)
const api = process.env.ENIGMA_TEST_API_BASE || 'http://localhost:8080'
const password = process.env.ENIGMA_DEMO_PASSWORD || 'enigma123'
async function call(path, token, body) {
  const response = await fetch(api + path, { method: body ? 'POST' : 'GET', headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) }, body: body ? JSON.stringify(body) : undefined })
  const text = await response.text()
  let data = text; try { data = JSON.parse(text) } catch { /* texto simples */ }
  return { status: response.status, data }
}
const check = (ok, label, extra = '') => { console.log(`${ok ? '✔' : '✖'} ${label}${extra ? ' → ' + extra : ''}`); if (!ok) process.exitCode = 1 }

const login = await call('/auth/login', '', { email: 'aluno@demo.enigma', password })
check(login.status === 200 && login.data.accessToken, 'login do aluno', String(login.status)); if (!login.data.accessToken) process.exit(1)
const token = login.data.accessToken
const students = await call('/alunos', token)
const me = Array.isArray(students.data) ? students.data[0] : null
check(me?.trilha?.id, 'aluno com trilha', me ? `${me.nome} · ${me.trilha?.nome} · ${me.pontos} pontos` : String(students.status)); if (!me?.trilha) process.exit(1)
const questions = await call(`/questoes?trilhaId=${me.trilha.id}`, token)
check(Array.isArray(questions.data) && questions.data.length > 0, 'questões da trilha', `${questions.data.length ?? 0} questões`)
check(!JSON.stringify(questions.data).includes('respostaCorreta'), 'gabarito não é enviado ao aluno')
const first = questions.data[0]
const sent = await call('/respostas', token, { alunoId: me.id, questaoId: first.id, alternativa: 'A' })
check(sent.status === 200 && typeof sent.data.acertou === 'boolean', 'POST /respostas', JSON.stringify(sent.data))
const again = await call('/respostas', token, { alunoId: me.id, questaoId: first.id, alternativa: 'A' })
check(again.status === 400, 'resposta repetida é recusada', String(again.data))
const other = students.data.find((student) => student.id !== me.id)
if (other) check((await call('/respostas', token, { alunoId: other.id, questaoId: first.id, alternativa: 'A' })).status === 403, 'não responde por outro aluno')
const forbidden = await call(`/questoes?trilhaId=${me.trilha.id + 1000}`, token)
check(forbidden.status === 403, 'trilha de outro aluno é negada', String(forbidden.status))
const after = (await call('/alunos', token)).data[0]
check(after.pontos >= me.pontos, 'pontos atualizados', `${me.pontos} → ${after.pontos}`)
