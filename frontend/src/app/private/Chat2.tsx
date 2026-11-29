import { useState } from 'react'
import type { FormEvent } from 'react'
import { Button } from '@atoms'
import { PageHeading } from '@molecules'
import { request } from '@/api/client'
import { reportRows, tracks } from './Trails'

interface Message {
  from: 'professor' | 'assistente'
  text: string
  mode?: string
}

const suggestions = ['Gere o relatório da trilha', 'Quem teve o melhor desempenho?', 'Quais alunos precisam de atenção?']

export function Chat() {
  const [trackId, setTrackId] = useState(tracks[0].id)
  const [question, setQuestion] = useState('')
  const [pending, setPending] = useState(false)
  const [messages, setMessages] = useState<Message[]>([
    { from: 'assistente', text: 'Escolha uma trilha e pergunte sobre o desempenho dos alunos.' },
  ])
  const track = tracks.find((item) => item.id === trackId) ?? tracks[0]

  async function ask(text: string) {
    const pergunta = text.trim()
    if (!pergunta || pending) return
    setMessages((current) => [...current, { from: 'professor', text: pergunta }])
    setQuestion('')
    setPending(true)
    try {
      const response = await request('/chat/relatorio', {
        method: 'POST',
        body: JSON.stringify({ pergunta, trilha: track.name, dados: reportRows(track) }),
      })
      const body = await response.json() as { resposta: string; modo: string }
      setMessages((current) => [...current, { from: 'assistente', text: body.resposta, mode: body.modo }])
    } catch {
      setMessages((current) => [...current, { from: 'assistente', text: 'Não foi possível gerar a resposta agora. Tente novamente.' }])
    } finally {
      setPending(false)
    }
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    void ask(question)
  }

  return <>
    <PageHeading eyebrow="Área de trabalho / Aprendizagem" title="Chat do professor" description="Pergunte sobre o desempenho dos alunos e gere o relatório da trilha." />
    {/* <div className="panel-alert" role="note"><p>Dados de demonstração: o chat usa as respostas simuladas da tela de Trilhas.</p></div> */}
    <section className="portal-panel">
      <label className="field"><span>Trilha</span>
        <select value={trackId} onChange={(event) => setTrackId(Number(event.target.value))}>
          {tracks.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
        </select>
      </label>
      <ul aria-live="polite" className="form-stack">
        {messages.map((message, index) => <li key={index}>
          <strong>{message.from === 'professor' ? 'Você' : 'Assistente'}</strong>
          {message.mode && <span className="subtle"> · {message.mode === 'ia' ? 'resposta da IA' : 'relatório automático'}</span>}
          <p style={{ whiteSpace: 'pre-wrap', margin: '4px 0 0' }}>{message.text}</p>
        </li>)}
        {pending && <li className="subtle" role="status">Gerando resposta…</li>}
      </ul>
      <div className="button-row">
        {suggestions.map((item) => <Button key={item} disabled={pending} onClick={() => void ask(item)}>{item}</Button>)}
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