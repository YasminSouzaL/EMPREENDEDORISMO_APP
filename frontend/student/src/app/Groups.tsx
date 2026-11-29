import { useEffect, useState, type FormEvent } from 'react'
import { DoorOpen, Pencil, Plus, Users } from 'lucide-react'
import { Button, Field } from '@atoms'
import { createGroup, groupPolicy, joinGroup, leaveGroup, renameGroup } from '@api'
import type { Course, StudentGroup } from '@/types/student'
function classLabel(id: string) {
  const grade = ['6º ano', '7º ano', '8º ano', '9º ano', '1ª série', '2ª série', '3ª série', '1º ano', '2º ano', '3º ano', '4º ano', '5º ano']
  const parts = id.split('-'), index = Number(parts.at(-2)) - 1
  return `${grade[index] ?? 'Turma'} ${parts.at(-1)?.toUpperCase() ?? ''}`
}
export function Groups({ token, courses, groups, onReload }: { token: string; courses: Course[]; groups: StudentGroup[]; onReload: () => void }) {
  const contexts = courses.flatMap((course) => (course.classIds ?? []).map((classId) => ({ course, classId, key: `${course.id}:${classId}` })))
  const [contextKey, setContextKey] = useState('')
  const [editing, setEditing] = useState<string | null>(null)
  const [pending, setPending] = useState(false)
  const [message, setMessage] = useState('')
  const [policy, setPolicy] = useState<{ capacity: number; minimumMembers: number } | null>(null)
  const [policyError, setPolicyError] = useState('')
  const [policyVersion, setPolicyVersion] = useState(0)
  const selected = contexts.find((item) => item.key === contextKey) ?? contexts[0]
  const courseId = selected?.course.id, classId = selected?.classId
  useEffect(() => {
    setPolicy(null); setPolicyError('')
    if (!courseId || !classId) return
    const controller = new AbortController()
    void groupPolicy(token, courseId, classId, controller.signal).then((result) => { if (!controller.signal.aborted) setPolicy(result) }).catch((error: Error) => { if (!controller.signal.aborted) setPolicyError(error.message) })
    return () => controller.abort()
  }, [token, courseId, classId, policyVersion])
  const own = groups.filter((group) => group.own)
  const available = groups.filter((group) => !group.own && (!selected || group.courseId === selected.course.id && group.classId === selected.classId))
  const alreadyJoined = selected && own.some((group) => group.courseId === selected.course.id && group.classId === selected.classId)
  async function mutate(action: () => Promise<unknown>, success: string) {
    setPending(true); setMessage('')
    try { await action(); setEditing(null); setMessage(success); onReload() }
    catch (error) { setMessage(error instanceof Error ? error.message : 'Não foi possível atualizar sua equipe.') }
    finally { setPending(false) }
  }
  function create(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!selected) return
    const name = String(new FormData(event.currentTarget).get('name') ?? '').trim()
    void mutate(() => createGroup(token, { name, courseId: selected.course.id, classId: selected.classId }), 'Equipe criada! Convide um colega da turma para participar.')
  }
  return <section><div className="section-heading"><div><p className="eyebrow">JUNTOS A GENTE VAI MAIS LONGE</p><h2>Escolha sua equipe</h2></div><Users size={24} className="text-accent" /></div><p className="mb-4 text-sm text-muted">Entre em uma equipe com vagas ou crie a sua. O professor define o limite; toda equipe precisa de pelo menos 2 integrantes para competir. As notas são individuais e privadas. Na liga, você acompanha a posição e o elo de cada equipe.</p>{message && <p className="feedback mb-4" role="status">{message}</p>}<div className="grid gap-4 md:grid-cols-2">{own.map((group) => <article className="team-card" key={group.id}><div className="team-avatar" aria-hidden="true">🚀</div><div className="min-w-0 flex-1"><span className="eyebrow">SUA EQUIPE · {courses.find((course) => course.id === group.courseId)?.name}</span><h3 className="text-xl font-bold break-words">{group.name}</h3><p className="text-sm text-muted">{group.memberCount} / {group.capacity} integrantes</p>{group.memberCount < 2 && <p className="group-forming">Em formação: precisa de mais um colega para entrar no ranking.</p>}{editing === group.id ? <form className="mt-4 grid gap-3" onSubmit={(event) => { event.preventDefault(); const name = String(new FormData(event.currentTarget).get('name')).trim(); void mutate(() => renameGroup(token, group.id, name), 'Nome da equipe atualizado.') }}><Field label="Nome da equipe" name="name" defaultValue={group.name} required minLength={2} maxLength={60} /><div className="flex flex-wrap gap-2"><Button type="submit" disabled={pending}>Salvar nome</Button><Button disabled={pending} onClick={() => setEditing(null)}>Cancelar</Button></div></form> : <div className="flex flex-wrap gap-2 mt-3"><Button disabled={pending} onClick={() => setEditing(group.id)}><Pencil size={14} /> Nomear</Button><Button disabled={pending} onClick={() => void mutate(() => leaveGroup(token, group.id), 'Você saiu da equipe. Agora pode escolher outra.')}><DoorOpen size={14} /> Sair da equipe</Button></div>}</div></article>)}</div><div className="panel grid gap-5 mt-5"><div><h3 className="text-lg font-bold">Encontre sua próxima equipe</h3><p className="text-sm text-muted mt-2">Uma equipe por disciplina e turma. Para trocar, saia da sua equipe atual primeiro.</p></div>{contexts.length ? <label className="grid gap-2 text-sm font-semibold">Disciplina e turma<select className="input" value={selected?.key ?? ''} onChange={(event) => setContextKey(event.target.value)}>{contexts.map((item) => <option key={item.key} value={item.key}>{item.course.name} · {classLabel(item.classId)}</option>)}</select></label> : <p className="text-muted">Sua escola precisa vincular você a uma turma antes de liberar as equipes.</p>}{selected && <><p className="group-policy"><Users size={17} /> {policy ? `De ${policy.minimumMembers} a ${policy.capacity} integrantes · limite definido pelo professor` : 'Consultando limite definido pelo professor…'}</p>{policyError && <div className="feedback error" role="alert">{policyError}<Button className="mt-2" onClick={() => setPolicyVersion((value) => value + 1)}>Consultar limite novamente</Button></div>}{!alreadyJoined && <form className="create-team-form" onSubmit={create}><Field name="name" label="Nome da nova equipe" required minLength={2} maxLength={60} placeholder="Ex.: Exploradores do Amanhã" /><Button type="submit" disabled={pending || !policy}><Plus size={17} /> Criar equipe</Button></form>}{alreadyJoined && <p className="feedback">Você já participa de uma equipe nesta turma. Pode continuar nela ou sair para escolher outra.</p>}<div className="available-teams">{available.map((group) => { const full = group.memberCount >= group.capacity; return <article className="available-team" key={group.id}><span className="team-mini-avatar" aria-hidden="true">✦</span><div><h4 className="font-bold break-words">{group.name}</h4><p>{group.memberCount} / {group.capacity} integrantes · {full ? 'Equipe completa' : `${group.capacity - group.memberCount} vagas`}</p><p>Notas individuais privadas</p></div><Button disabled={pending || full || !!alreadyJoined} onClick={() => void mutate(() => joinGroup(token, group.id), 'Você entrou na equipe. Boa jornada juntos!')}>{full ? 'Completa' : 'Entrar'}</Button></article> })}</div>{!available.length && <p className="text-sm text-muted">Nenhuma outra equipe nesta turma por enquanto. Crie uma e comece a reunir seus colegas!</p>}</>}</div></section>
}
