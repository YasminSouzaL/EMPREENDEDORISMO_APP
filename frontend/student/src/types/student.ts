export interface Profile { member: { id: string; name: string; role: string }; school: { name: string; accent: string; logo: string } }
export interface Assignment { id: string; title?: string; type?: string; courseId: string; courseName?: string; classId: string; questionIds: string[]; dueAt: string; completedAt?: string; selectionBasis: string; bonusPoints: number }
export interface CourseContent { id: string; title: string; body: string; url?: string }
export interface Course { id: string; name: string; teacher?: string; description?: string; contents: CourseContent[]; classIds: string[]; groupCapacity: number; minimumGroupMembers: number }
export interface StudentGroup { id: string; name: string; courseId?: string; classId?: string; own?: boolean; memberCount: number; rank?: number; league?: string; capacity: number; minimumMembers: number; status: 'forming' | 'active' }
export interface Question { id: string; prompt: string; minSeconds: number; maxSeconds: number; startedAt: string; images?: string[]; source?: { url: string; provider: string; year: number }; options: { id: string; text: string; image?: string }[] }
export interface Attempt { questionId: string; correct: boolean; seconds: number; points: number; selectedOptionId: string }
export interface Answer { correct: boolean; correctOptionId: string; points: number; seconds: number }
export interface Trilha { id: number; nome: string }
export interface Aluno { id: number; nome: string; matricula: string; turma: string; pontos: number; trilha?: Trilha }
export type Alternativa = 'A' | 'B' | 'C'
export interface TrackQuestion { id: number | string; prompt: string; points?: number; options: { letter: Alternativa; text: string }[] }
export interface TrackAnswer { questionId: string; chosen: Alternativa; correct?: boolean; correctLetter?: Alternativa; points?: number; previous?: boolean }
export interface TrackProgress { basePoints: number; answers: TrackAnswer[] }
export interface TrackResult { trackId: number; trackName: string; finishedAt: string; total: number; correct: number | null; points: number | null; answers: TrackAnswer[] }
export interface Ranking { rounds: { id: string; title: string; ownPoints: number; groups: { id?: string; name: string; rank?: number; league?: string; own?: boolean; memberCount?: number }[] }[]; rewards: { id: string; name: string; icon: string }[] }
export interface AiContext { assignmentId?: string; questionId?: string; courseId?: string; contentId?: string; label: string }
export interface AiMessage { role: 'user' | 'assistant'; text: string }
export interface AiReply { reply: string; provider: 'gemini' | 'local'; guardrail: boolean }
