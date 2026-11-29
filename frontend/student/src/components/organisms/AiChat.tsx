import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Bot, Send, Sparkles, X } from 'lucide-react'
import { aiChat } from '@api'
import type { AiContext, AiMessage, AiReply } from '@/types/student'
export function AiChat({ token, context }: { token: string; context: AiContext }) {
  const key = [context.assignmentId, context.questionId, context.courseId, context.contentId].join(':')
  return <ContextChat key={key} token={token} context={context} />
}
function ContextChat({ token, context }: { token: string; context: AiContext }) {
  const [open, setOpen] = useState(false)
  const [messages, setMessages] = useState<(AiMessage & Partial<Omit<AiReply, 'reply'>>)[]>([])
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')
  const [draft, setDraft] = useState('')
  const request = useRef<AbortController | null>(null)
  const input = useRef<HTMLTextAreaElement>(null)
  const trigger = useRef<HTMLButtonElement>(null)
  const end = useRef<HTMLDivElement>(null)
  useEffect(() => () => request.current?.abort(), [])
  useEffect(() => { if (open) input.current?.focus() }, [open])
  useEffect(() => { if (open) end.current?.scrollIntoView({ block: 'nearest' }) }, [messages, pending, open])
  function close() { setOpen(false); trigger.current?.focus() }
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const text = draft.trim()
    if (!text || pending) return
    const controller = new AbortController(); request.current = controller
    const history = messages.slice(-10).map(({ role, text }) => ({ role, text }))
    setMessages((items) => [...items, { role: 'user', text }]); setDraft(''); setPending(true); setError('')
    try {
      const { label: _label, ...ids } = context
      const reply = await aiChat(token, { message: text, ...ids, history }, controller.signal)
      if (!controller.signal.aborted) setMessages((items) => [...items, { role: 'assistant', text: reply.reply, provider: reply.provider, guardrail: reply.guardrail }])
    } catch (reason) {
      if (!controller.signal.aborted) { setError(reason instanceof Error ? reason.message : 'Não foi possível conversar agora.'); setMessages((items) => items.slice(0, -1)); setDraft(text) }
    } finally { if (!controller.signal.aborted) { setPending(false); request.current = null } }
  }
  return <aside className="ai-widget" aria-label="Apoio de estudo">{open && <section className="ai-chat" id="ai-chat-panel" role="dialog" aria-modal="false" aria-labelledby="ai-chat-title" onKeyDown={(event) => { if (event.key === 'Escape') { event.stopPropagation(); close() } }}><header className="ai-chat-header"><span className="ai-avatar"><Bot size={23} /></span><div><h2 id="ai-chat-title">Lumi · apoio de estudo</h2><p>Vamos pensar juntos?</p></div><button className="ai-close" onClick={close} aria-label="Fechar apoio de estudo"><X size={20} /></button></header><div className="ai-context"><Sparkles size={15} /><span>{context.label}</span></div><div className="ai-messages" role="log" aria-live="polite" aria-relevant="additions"><p className="ai-intro">Posso explicar conceitos e sugerir caminhos, sem entregar respostas. Uso o contexto selecionado. Ao trocar de questão ou conteúdo, começamos outra conversa.</p>{!messages.length && <p className="ai-message assistant">Que ideia você quer entender melhor? Conte o que já tentou.</p>}{messages.map((message, index) => <div className={`ai-message ${message.role}`} key={index}><span className="sr-only">{message.role === 'user' ? 'Você: ' : 'Lumi: '}</span><p>{message.text}</p>{message.role === 'assistant' && <small>{message.provider === 'gemini' ? 'Apoio por IA Gemini · confira com seu professor' : 'Orientação local · sem geração por IA'}{message.guardrail ? ' · apoio sem entregar o gabarito' : ''}</small>}</div>)}{pending && <p className="ai-pending" role="status">Organizando uma pista para você…</p>}<div ref={end} /></div>{error && <p className="ai-error" role="alert">{error}</p>}<form className="ai-chat-form" onSubmit={(event) => void submit(event)}><label htmlFor="ai-message" className="sr-only">Sua dúvida de estudo</label><textarea id="ai-message" ref={input} value={draft} onChange={(event) => setDraft(event.target.value)} maxLength={1500} rows={2} placeholder="Qual conceito você quer explorar?" disabled={pending} required /><button type="submit" disabled={pending || !draft.trim()} aria-label="Enviar dúvida"><Send size={19} /></button><p>Evite dados pessoais. A IA pode errar; confirme as explicações.</p></form></section>}<button className="ai-fab" ref={trigger} aria-expanded={open} aria-controls={open ? 'ai-chat-panel' : undefined} aria-label={open ? 'Fechar apoio de estudo' : 'Abrir Lumi, apoio de estudo com IA'} onClick={() => open ? close() : setOpen(true)}>{open ? <X size={26} /> : <Bot size={28} />}</button></aside>
}
