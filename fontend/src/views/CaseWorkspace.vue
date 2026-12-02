<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import {
  downloadFile, generateDraft, getCase, getMessages, listDrafts, listMaterials,
  streamChat, updateCase, uploadMaterial,
} from '../api'

const route = useRoute()
const caseId = route.params.id
const activeTab = ref('facts')
const lawCase = ref(null)
const messages = ref([])
const materials = ref([])
const drafts = ref([])
const error = ref('')
const question = ref('')
const streaming = ref(false)
const streamText = ref('')
const streamCitations = ref([])
const uploadBusy = ref(false)
const draftForm = reactive({ templateType: 'CIVIL_COMPLAINT', title: '', notes: '' })
const facts = reactive({
  userRole: '', counterparty: '', timeline: '', objective: '',
  amount: '', importantDate: '', knownDeadline: '', existingEvidence: '',
})

const templates = {
  CIVIL_COMPLAINT: '民事起诉状', CIVIL_DEFENSE: '民事答辩状', EVIDENCE_INDEX: '证据目录',
  LEGAL_OPINION: '法律意见摘要', NOTICE_LETTER: '通知函',
}

onMounted(loadAll)

async function loadAll() {
  try {
    const [caseData, chat, files, docs] = await Promise.all([
      getCase(caseId), getMessages(caseId), listMaterials(caseId), listDrafts(caseId),
    ])
    lawCase.value = caseData
    messages.value = chat
    materials.value = files
    drafts.value = docs
    Object.assign(facts, caseData.facts || {})
  } catch (exception) {
    error.value = exception.message
  }
}

async function saveFacts() {
  error.value = ''
  try {
    lawCase.value = await updateCase(caseId, {
      title: lawCase.value.title,
      status: 'IN_PROGRESS',
      facts: Object.fromEntries(Object.entries(facts).filter(([, value]) => value)),
    })
  } catch (exception) {
    error.value = exception.message
  }
}

async function send() {
  const text = question.value.trim()
  if (!text || streaming.value) return
  streaming.value = true
  streamText.value = ''
  streamCitations.value = []
  messages.value.push({ role: 'USER', content: text, citations: [] })
  question.value = ''
  error.value = ''
  try {
    await streamChat(caseId, text, (event, payload) => {
      if (event === 'token') streamText.value += payload.data || ''
      if (event === 'done') {
        streamCitations.value = payload.citations || []
        if (payload.data) streamText.value += `\n\n${payload.data}`
      }
      if (event === 'error') error.value = payload.data || '回答生成失败'
    })
    messages.value.push({
      role: 'ASSISTANT',
      content: streamText.value,
      citations: streamCitations.value,
    })
  } catch (exception) {
    error.value = exception.message
  } finally {
    streaming.value = false
  }
}

async function upload(event) {
  const file = event.target.files?.[0]
  if (!file) return
  uploadBusy.value = true
  try {
    materials.value.unshift(await uploadMaterial(caseId, file))
    event.target.value = ''
  } catch (exception) {
    error.value = exception.message
  } finally {
    uploadBusy.value = false
  }
}

async function createDraft() {
  error.value = ''
  try {
    const draft = await generateDraft(caseId, draftForm)
    drafts.value.unshift(draft)
  } catch (exception) {
    error.value = exception.message
  }
}

const currentStatus = computed(() => lawCase.value?.status || '')
</script>

<template>
  <p v-if="!lawCase">加载中…</p>
  <template v-else>
    <section class="page-head">
      <div><span class="tag">{{ currentStatus }}</span><h1>{{ lawCase.title }}</h1></div>
      <RouterLink class="button" to="/cases">返回案件列表</RouterLink>
    </section>
    <p v-if="error" class="error">{{ error }}</p>
    <nav class="tabs">
      <button v-for="tab in ['facts','chat','materials','drafts']" :key="tab"
              :class="{ active: activeTab === tab }" @click="activeTab = tab">
        {{ {facts:'案件事实',chat:'法律咨询',materials:'案件材料',drafts:'文书草稿'}[tab] }}
      </button>
    </nav>

    <section v-if="activeTab === 'facts'" class="panel form-grid">
      <label class="wide">案件名称<input v-model="lawCase.title" /></label>
      <label>您的身份<input v-model="facts.userRole" /></label>
      <label>对方身份<input v-model="facts.counterparty" /></label>
      <label class="wide">事实与时间线<textarea v-model="facts.timeline" rows="7" /></label>
      <label class="wide">希望达到的结果<textarea v-model="facts.objective" rows="3" /></label>
      <label>争议金额<input v-model="facts.amount" /></label>
      <label>关键日期<input v-model="facts.importantDate" type="date" /></label>
      <label class="wide">已知期限<textarea v-model="facts.knownDeadline" rows="2" /></label>
      <label class="wide">现有证据<textarea v-model="facts.existingEvidence" rows="3" /></label>
      <div class="actions wide"><button class="primary" @click="saveFacts">保存事实</button></div>
    </section>

    <section v-if="activeTab === 'chat'" class="panel chat">
      <div class="messages">
        <article v-for="(message, index) in messages" :key="index" :class="['message', message.role.toLowerCase()]">
          <strong>{{ message.role === 'USER' ? '我' : '法律助手' }}</strong>
          <p class="pre-wrap">{{ message.content }}</p>
          <ul v-if="message.citations?.length" class="citations">
            <li v-for="citation in message.citations" :key="citation.sourceId + citation.article">
              {{ citation.title }} {{ citation.article }}
            </li>
          </ul>
        </article>
        <article v-if="streaming" class="message assistant">
          <strong>法律助手</strong><p class="pre-wrap">{{ streamText || '正在检索法规…' }}</p>
        </article>
      </div>
      <form class="chat-input" @submit.prevent="send">
        <textarea v-model="question" rows="3" maxlength="4000"
                  placeholder="说明争议事实、时间节点和您希望解决的问题…" />
        <button class="primary" :disabled="streaming || !question.trim()">发送</button>
      </form>
    </section>

    <section v-if="activeTab === 'materials'" class="panel">
      <div class="page-head">
        <div><h2>案件材料</h2><p class="muted">第一版支持可复制文本的 PDF 和 DOCX。</p></div>
        <label class="button">
          {{ uploadBusy ? '上传中…' : '上传材料' }}
          <input class="hidden-input" type="file" accept=".pdf,.docx" @change="upload" />
        </label>
      </div>
      <ul class="file-list">
        <li v-for="file in materials" :key="file.id">
          <span>{{ file.originalName }} <small>{{ Math.ceil(file.sizeBytes / 1024) }} KB</small></span>
          <button class="link-button" @click="downloadFile(`/law/cases/${caseId}/materials/${file.id}/download`)">下载</button>
        </li>
      </ul>
    </section>

    <section v-if="activeTab === 'drafts'" class="panel form-grid">
      <label>文书类型<select v-model="draftForm.templateType">
        <option v-for="(name, value) in templates" :key="value" :value="value">{{ name }}</option>
      </select></label>
      <label>文书标题<input v-model="draftForm.title" placeholder="留空使用模板名称" /></label>
      <label class="wide">补充说明<textarea v-model="draftForm.notes" rows="3" /></label>
      <div class="actions wide"><button class="primary" @click="createDraft">生成草稿</button></div>
      <ul class="file-list wide">
        <li v-for="draft in drafts" :key="draft.id">
          <span>{{ draft.title }} <small>v{{ draft.version }}</small></span>
          <span>
            <button class="link-button" @click="downloadFile(`/law/cases/${caseId}/drafts/${draft.id}/download?format=docx`)">DOCX</button>
            <button class="link-button" @click="downloadFile(`/law/cases/${caseId}/drafts/${draft.id}/download?format=pdf`)">PDF</button>
          </span>
        </li>
      </ul>
    </section>
  </template>
</template>
