import { useState } from 'react'
import type { FormEvent } from 'react'
import { Button } from '@atoms'
import { PageHeading } from '@molecules'
import { reportRows, tracks } from './Trails'

type Track = (typeof tracks)[number]

interface Message {
  from: 'professor' | 'assistente'
  text: string
}

const suggestions = ['Gere o relatório da trilha', 'Quem teve o melhor desempenho?', 'Quais alunos precisam de atenção?']

function has(text: string, words: string[]) {
  const clean = text.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '')
  return words.some((word) => clean.includes(word))
}

// Respostas simuladas: geradas aqui mesmo, a partir dos dados de demonstração da tela de Trilhas.
function reply(question: string, track: Track) {
  const rows = reportRows(track)
  const answered = rows.reduce((sum, row) => sum + row.respondidas, 0)
  const hits = rows.reduce((sum, row) => sum + row.acertos, 0)
  const rate = answered ? Math.round((hits / answered) * 100) : 0
  const best = [...rows].sort((a, b) => b.pontos - a.pontos)[0]
  const attention = rows.filter((row) => row.respondidas === 0 || row.erros > row.acertos)
  const unfinished = rows.filter((row) => row.respondidas < track.questions.length)
  const perQuestion = track.questions.map((item, index) => {
    const given = Object.values(track.answers).filter((answer) => answer.length > index)
    const ok = given.filter((answer) => answer[index] === item.correct).length
    return { text: item.text, rate: given.length ? Math.round((ok / given.length) * 100) : 0 }
  })
  const hardest = [...perQuestion].sort((a, b) => a.rate - b.rate)[0]
  const names = (list: typeof rows) => (list.length ? list.map((row) => row.aluno).join(', ') : 'nenhum aluno')

  if (/^\s*(oi|ola|bom dia|boa tarde|boa noite)\b/i.test(question.normalize('NFD').replace(/[\u0300-\u036f]/g, ''))) {
    return 'Olá, professor! Posso resumir a trilha “' + track.name + '”, apontar quem foi melhor ou quem precisa de reforço.'
  }
  if (has(question, ['melhor', 'destaque', 'mais acert', 'maior pontuacao'])) {
    return best.aluno + ' teve o melhor desempenho na trilha, com ' + best.pontos + ' pontos e ' + best.acertos + ' acertos.'
  }
  if (has(question, ['atencao', 'reforco', 'dificuldade', 'pior', 'ajuda'])) {
    return 'Precisam de atenção: ' + names(attention) + '. Critério: nenhuma resposta ou mais erros do que acertos.'
  }
  if (has(question, ['dificil', 'questao', 'errou', 'erraram'])) {
    return 'A questão com menor taxa de acerto foi “' + hardest.text + '” (' + hardest.rate + '% de acerto). Vale retomar esse conteúdo em aula.'
  }
  if (has(question, ['terminou', 'conclu', 'andamento', 'pendente', 'faltam'])) {
    return unfinished.length
      ? 'Ainda não terminaram a trilha: ' + names(unfinished) + '.'
      : 'Todos os alunos concluíram a trilha.'
  }
  if (has(question, ['taxa', 'media', 'acerto'])) {
    return 'A taxa de acerto da turma nesta trilha é de ' + rate + '% (' + hits + ' acertos em ' + answered + ' respostas).'
  }
  const lines = rows.map((row) => '• ' + row.aluno + ': ' + row.acertos + ' acertos, ' + row.erros + ' erros, ' + row.pontos + ' pontos')
  return [
    'Relatório da trilha ' + track.name,
    rows.length + ' alunos, ' + answered + ' respostas, taxa de acerto de ' + rate + '%.',
    'Melhor desempenho: ' + best.aluno + ' (' + best.pontos + ' pontos).',
    'Precisam de atenção: ' + names(attention) + '.',
    ...lines,
  ].join('\n')
}

export function Chat() {
  const [trackId, setTrackId] = useState(tracks[0].id)
  const [question, setQuestion] = useState('')
  const [pending, setPending] = useState(false)
  const [messages, setMessages] = useState<Message[]>([
    { from: 'assistente', text: 'Olá, professor! Escolha uma trilha e pergunte sobre o desempenho dos alunos.' },
  ])
  const track = tracks.find((item) => item.id === trackId) ?? tracks[0]

  function ask(text: string) {
    const pergunta = text.trim()
    if (!pergunta || pending) return
    setMessages((current) => [...current, { from: 'professor', text: pergunta }])
    setQuestion('')
    setPending(true)
    window.setTimeout(() => {
      setMessages((current) => [...current, { from: 'assistente', text: reply(pergunta, track) }])
      setPending(false)
    }, 700)
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    ask(question)
  }

  return <>
    <div className="panel-alert" role="note">
      <p><strong>Conversa simulada.</strong> Os dados são de demonstração e as respostas são geradas no próprio portal. A IA ainda não está conectada.</p>
    </div>
    <PageHeading eyebrow="Área de trabalho / Aprendizagem" title="Chat do professor" description="Pergunte sobre o desempenho dos alunos e gere o relatório da trilha." />
    <section className="portal-panel">
      <label className="field"><span>Trilha</span>
        <select value={trackId} onChange={(event) => setTrackId(Number(event.target.value))}>
          {tracks.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
        </select>
      </label>
      <ul aria-live="polite" className="form-stack">
        {messages.map((message, index) => <li key={index}>
          <strong>{message.from === 'professor' ? 'Professor Paulo' : 'Assistente (simulado)'}</strong>
          <p style={{ whiteSpace: 'pre-wrap', margin: '4px 0 0' }}>{message.text}</p>
        </li>)}
        {pending && <li className="subtle" role="status">Assistente está digitando…</li>}
      </ul>
      <div className="button-row">
        {suggestions.map((item) => <Button key={item} disabled={pending} onClick={() => ask(item)}>{item}</Button>)}
      </div>
      <form className="form-stack" onSubmit={submit}>
        <label className="field"><span>Sua pergunta</span>
          <input value={question} onChange={(event) => setQuestion(event.target.value)} maxLength={500} placeholder="Ex.: quem precisa de reforço?" />
        </label>
        <div className="button-row"><Button type="submit" className="button-primary" disabled={pending || !question.trim()}>Enviar</Button></div>
      </form>
    </section>
  </>
}