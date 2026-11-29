import { useEffect, useState, type FormEvent } from 'react'
import { request } from '@api/client'

export function GroupPolicySettings({ token, courseId, classId, onSaved }: { token: string; courseId: string; classId: string; onSaved: () => void }) {
  const [capacity, setCapacity] = useState(4)
  const [pending, setPending] = useState(false)
  const [message, setMessage] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    const query = new URLSearchParams({ courseId, classId })
    void request(`/teaching/group-policy?${query}`, { signal: controller.signal }, token).then(response => response.json()).then((value: { capacity: number }) => { if (!controller.signal.aborted) setCapacity(value.capacity) }).catch(() => { if (!controller.signal.aborted) setMessage('Não foi possível consultar o tamanho dos grupos.') })
    return () => controller.abort()
  }, [token, courseId, classId])
  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!Number.isInteger(capacity) || capacity < 2 || capacity > 100) { setMessage('Defina um limite entre 2 e 100 integrantes.'); return }
    setPending(true); setMessage('')
    try { await request('/teaching/group-policy', { method: 'PATCH', body: JSON.stringify({ courseId, classId, capacity }) }, token); setMessage('Tamanho salvo. Os alunos podem escolher os colegas no portal do estudante.'); onSaved() }
    catch { setMessage('Não foi possível salvar. O limite não pode ficar abaixo de um grupo já formado.') }
    finally { setPending(false) }
  }
  return <form className="workspace-panel grid gap-3" onSubmit={event => void save(event)}><h2 className="text-lg font-semibold">Tamanho dos grupos</h2><p>Os alunos escolhem seus colegas. Você define o máximo por equipe nesta disciplina e turma. Grupos precisam de pelo menos dois integrantes para entrar no ranking; uma equipe recém-criada aguarda um parceiro.</p><label className="grid gap-1 text-sm">Máximo de integrantes<input className="workspace-input" type="number" min={2} max={100} required value={capacity} onChange={event => setCapacity(Number(event.target.value))} /></label><button className="workspace-button" disabled={pending}>{pending ? 'Salvando…' : 'Salvar tamanho dos grupos'}</button>{message && <p role="status">{message}</p>}</form>
}
