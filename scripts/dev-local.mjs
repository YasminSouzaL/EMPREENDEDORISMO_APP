#!/usr/bin/env node
// Sobe o backend (H2 em memória, com dados de demonstração) e o site do estudante.
// Uso: node scripts/dev-local.mjs [--admin]   (ou `npm run dev:local` dentro de frontend/)
import { spawn, spawnSync } from 'node:child_process'
import { existsSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'

const root = join(dirname(fileURLToPath(import.meta.url)), '..')
const backend = join(root, 'backend')
const frontend = join(root, 'frontend')
const win = process.platform === 'win32'
const withAdmin = process.argv.includes('--admin')
const password = process.env.ENIGMA_DEMO_PASSWORD || 'enigma123'
const children = []

function fail(message) { console.error(`\n✖ ${message}\n`); process.exit(1) }
function has(command, args = ['--version']) { return spawnSync(command, args, { shell: win, stdio: 'ignore' }).status === 0 }

// 1. Pré-requisitos
if (Number(process.versions.node.split('.')[0]) < 22) fail(`Node.js 22.12 ou mais novo é necessário (você tem ${process.version}).`)
if (!has('java', ['-version'])) fail('Java (JDK 17 ou mais novo) não foi encontrado. Instale o JDK e abra um novo terminal.')
const maven = process.env.ENIGMA_MVN === 'mvn' && has('mvn') ? ['mvn'] : existsSync(join(backend, win ? 'mvnw.cmd' : 'mvnw')) ? (win ? ['mvnw.cmd'] : ['sh', 'mvnw']) : has('mvn') ? ['mvn'] : null
if (!maven) fail('Maven não encontrado e o backend não tem o mvnw.')

// 2. Dependências do front (só na primeira vez)
if (!existsSync(join(frontend, 'node_modules'))) {
  console.log('→ Instalando dependências do front (primeira vez, pode demorar)…')
  if (spawnSync('npm', ['ci'], { cwd: frontend, shell: win, stdio: 'inherit' }).status !== 0) fail('Falha ao instalar as dependências (npm ci).')
}

function start(name, command, args, cwd, env = {}) {
  const child = spawn(command, args, { cwd, shell: win, detached: !win, env: { ...process.env, ...env }, stdio: ['ignore', 'pipe', 'pipe'] })
  const tag = `[${name}] `
  const pipe = (stream, out) => stream.on('data', (chunk) => String(chunk).split(/\r?\n/).filter(Boolean).forEach((line) => out.write(tag + line + '\n')))
  pipe(child.stdout, process.stdout); pipe(child.stderr, process.stderr)
  child.on('exit', (code) => { if (!shuttingDown) { console.error(`\n✖ ${name} parou (código ${code}). Encerrando tudo.`); stop(code || 1) } })
  children.push(child)
}

let shuttingDown = false
function stop(code = 0) {
  shuttingDown = true
  for (const child of children) { try { win ? spawnSync('taskkill', ['/pid', String(child.pid), '/T', '/F'], { stdio: 'ignore' }) : process.kill(-child.pid) } catch { child.kill() } }
  setTimeout(() => process.exit(code), 300)
}
process.on('SIGINT', () => stop()); process.on('SIGTERM', () => stop())

// 3. Backend e front
console.log('→ Subindo o backend (a primeira vez baixa dependências do Maven e leva alguns minutos)…')
start('backend', maven[0], [...maven.slice(1), 'spring-boot:run'], backend, {
  ENIGMA_DEMO_ENABLED: 'true', ENIGMA_DEMO_PASSWORD: password,
  ENIGMA_CORS_ORIGINS: 'http://localhost:5173,http://localhost:5174',
})
start('aluno', 'npm', ['run', 'dev:student'], frontend)
if (withAdmin) start('admin', 'npm', ['run', 'dev:admin'], frontend)

// 4. Avisa quando a API responder
const started = Date.now()
const timer = setInterval(async () => {
  try { await fetch('http://localhost:8080/'); clearInterval(timer) } catch { if (Date.now() - started < 15 * 60 * 1000) return; clearInterval(timer); return }
  console.log(`
✔ Tudo no ar!
   Site do estudante:  http://localhost:5174${withAdmin ? '\n   Administração:      http://localhost:5173' : ''}
   API:                http://localhost:8080

   Contas de demonstração (senha: ${password})
     aluno@demo.enigma · professor@demo.enigma · admin@demo.enigma

   Para parar tudo, aperte Ctrl+C.
`)
}, 2000)
