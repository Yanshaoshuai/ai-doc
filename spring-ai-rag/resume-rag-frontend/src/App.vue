<script setup>
import { ref } from 'vue'

const file = ref(null)
const candidateName = ref('')
const candidatePhone = ref('')
const resumeNameOverride = ref('')

const uploadResult = ref(null)
const uploadError = ref('')
const uploading = ref(false)

const chatCandidatePhone = ref('')
const question = ref('')
const answer = ref('')
const chatError = ref('')
const chatLoading = ref(false)

function onFile(e) {
  const f = e.target.files?.[0]
  file.value = f || null
  uploadError.value = ''
}

async function uploadResume() {
  uploadError.value = ''
  uploadResult.value = null
  if (!file.value) {
    uploadError.value = '请选择 .md 简历文件'
    return
  }
  if (!candidateName.value.trim() || !candidatePhone.value.trim()) {
    uploadError.value = '请填写候选人姓名与手机号'
    return
  }
  uploading.value = true
  try {
    const fd = new FormData()
    fd.append('file', file.value)
    fd.append('candidateName', candidateName.value.trim())
    fd.append('candidatePhone', candidatePhone.value.trim())
    const rn = resumeNameOverride.value.trim()
    if (rn) {
      fd.append('resumeName', rn)
    }
    const res = await fetch('/api/resumes', { method: 'POST', body: fd })
    if (!res.ok) {
      const t = await res.text()
      throw new Error(t || res.statusText)
    }
    const data = await res.json()
    uploadResult.value = data
    chatCandidatePhone.value = candidatePhone.value.trim()
  } catch (e) {
    uploadError.value = e.message || String(e)
  } finally {
    uploading.value = false
  }
}

async function ask() {
  chatError.value = ''
  answer.value = ''
  if (!chatCandidatePhone.value.trim()) {
    chatError.value = '请填写候选人手机号（与上传时一致，用于过滤向量片段）'
    return
  }
  if (!question.value.trim()) {
    chatError.value = '请输入问题'
    return
  }
  chatLoading.value = true
  try {
    const res = await fetch('/api/chat', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        question: question.value.trim(),
        candidatePhone: chatCandidatePhone.value.trim(),
      }),
    })
    if (!res.ok) {
      const t = await res.text()
      try {
        const j = JSON.parse(t)
        const msg = [j.detail, j.error, j.message].filter(Boolean).join(' — ') || t
        throw new Error(msg)
      } catch (parseErr) {
        if (parseErr instanceof SyntaxError) {
          throw new Error(t || res.statusText)
        }
        throw parseErr
      }
    }
    const data = await res.json()
    answer.value = data.answer || ''
  } catch (e) {
    chatError.value = e.message || String(e)
  } finally {
    chatLoading.value = false
  }
}
</script>

<template>
  <div class="page">
    <header class="hero">
      <h1>简历 RAG</h1>
      <p class="sub">
        上传 Markdown 简历，使用 Elasticsearch 8 向量检索与 Ollama（嵌入 / 重排 / 生成）进行问答。
      </p>
    </header>

    <section class="card">
      <h2>上传简历</h2>
      <p class="hint">
        元数据必填：<strong>简历名</strong>（可留空，将按文件名去掉 .md 自动生成）、<strong>候选人姓名</strong>、<strong>手机号</strong>。
      </p>
      <div class="grid">
        <label class="field">
          <span>Markdown 文件（.md）</span>
          <input type="file" accept=".md,text/markdown" @change="onFile" />
        </label>
        <label class="field">
          <span>简历名（可选）</span>
          <input v-model="resumeNameOverride" type="text" placeholder="留空则使用文件名（不含扩展名）" />
        </label>
        <label class="field">
          <span>候选人姓名</span>
          <input v-model="candidateName" type="text" autocomplete="name" placeholder="张三" />
        </label>
        <label class="field">
          <span>候选人手机号</span>
          <input v-model="candidatePhone" type="tel" autocomplete="tel" placeholder="13800138000" />
        </label>
      </div>
      <button class="btn primary" type="button" :disabled="uploading" @click="uploadResume">
        {{ uploading ? '上传中…' : '上传并入库' }}
      </button>
      <p v-if="uploadError" class="err">{{ uploadError }}</p>
      <div v-if="uploadResult" class="ok">
        已索引「{{ uploadResult.resumeName }}」，共 {{ uploadResult.chunkCount }} 个片段。
      </div>
    </section>

    <section class="card">
      <h2>针对简历提问</h2>
      <div class="grid">
        <label class="field full">
          <span>候选人手机号（用于过滤片段）</span>
          <input v-model="chatCandidatePhone" type="tel" autocomplete="tel" placeholder="与上传时填写的手机号一致" />
        </label>
        <label class="field full">
          <span>问题</span>
          <textarea v-model="question" rows="4" placeholder="例如：候选人的工作经历有哪些？" />
        </label>
      </div>
      <button class="btn primary" type="button" :disabled="chatLoading" @click="ask">
        {{ chatLoading ? '生成中…' : '提问' }}
      </button>
      <p v-if="chatError" class="err">{{ chatError }}</p>
      <article v-if="answer" class="answer">
        <h3>回答</h3>
        <pre>{{ answer }}</pre>
      </article>
    </section>
  </div>
</template>

<style scoped>
.page {
  max-width: 880px;
  margin: 0 auto;
  padding: 2rem 1.25rem 4rem;
}

.hero h1 {
  margin: 0 0 0.5rem;
  font-size: 1.75rem;
  letter-spacing: -0.02em;
}

.sub {
  margin: 0;
  color: #475569;
  font-size: 0.95rem;
}

.card {
  background: #fff;
  border-radius: 12px;
  padding: 1.25rem 1.5rem;
  margin-top: 1.5rem;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.08);
}

.card h2 {
  margin: 0 0 0.75rem;
  font-size: 1.1rem;
}

.hint {
  margin: 0 0 1rem;
  font-size: 0.9rem;
  color: #64748b;
}

.grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 1rem;
}

@media (max-width: 720px) {
  .grid {
    grid-template-columns: 1fr;
  }
}

.field {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
  font-size: 0.85rem;
  color: #334155;
}

.field.full {
  grid-column: 1 / -1;
}

.field input,
.field textarea {
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  padding: 0.5rem 0.65rem;
  font: inherit;
}

.btn {
  margin-top: 1rem;
  border: none;
  border-radius: 8px;
  padding: 0.55rem 1rem;
  font: inherit;
  cursor: pointer;
}

.btn.primary {
  background: #0f172a;
  color: #fff;
}

.btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.err {
  color: #b91c1c;
  margin-top: 0.75rem;
  font-size: 0.9rem;
}

.ok {
  margin-top: 0.75rem;
  color: #15803d;
  font-size: 0.9rem;
}

.answer {
  margin-top: 1rem;
  padding-top: 1rem;
  border-top: 1px solid #e2e8f0;
}

.answer h3 {
  margin: 0 0 0.5rem;
  font-size: 1rem;
}

.answer pre {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 0.9rem;
  line-height: 1.55;
  color: #0f172a;
}
</style>
