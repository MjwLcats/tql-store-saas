<template>
  <div class="page dashboard-page">
    <section class="welcome-panel">
      <div>
        <h1>{{ greeting }}，{{ store.profile?.displayName }}</h1>
        <p>{{ today }}，愿今天的每一家门店都运转顺畅。</p>
      </div>
      <div class="welcome-actions">
        <a-button v-if="isMerchant" type="primary" @click="openAgent">
          <template #icon><IconMessage /></template>
          问同庆楼 Agent
        </a-button>
        <a-button :type="isMerchant ? 'secondary' : 'primary'" @click="router.push('/content')">进入内容管理</a-button>
      </div>
    </section>
    <section class="overview-strip">
      <div><span>当前组织</span><strong>{{ store.profile?.tenantName }}</strong></div>
      <div><span>登录端</span><strong>{{ config.clientType === 'PLATFORM' ? 'SaaS 平台端' : '商家运营端' }}</strong></div>
      <div><span>可用菜单</span><strong>{{ store.menus.length }} 项</strong></div>
    </section>
    <section class="guide-section">
      <div class="section-heading"><h2>开始工作</h2><p>常用功能入口</p></div>
      <div class="guide-list">
        <button v-if="isMerchant" type="button" @click="openAgent"><IconMessage /><span><strong>同庆楼 Agent</strong><small>咨询门店经营、成本、盘点与内容运营问题</small></span><IconRight /></button>
        <button type="button" @click="router.push('/content')"><IconFile /><span><strong>内容管理</strong><small>查询和查看运营内容</small></span><IconRight /></button>
        <button type="button" @click="router.push('/profile')"><IconUser /><span><strong>个人中心</strong><small>查看当前账号与租户信息</small></span><IconRight /></button>
      </div>
    </section>

    <a-drawer
      v-model:visible="agentVisible"
      title="同庆楼 Agent"
      :width="560"
      :footer="false"
      unmount-on-close
      @open="focusComposer"
    >
      <div class="agent-shell">
        <div class="agent-intro">
          <strong>门店经营助手</strong>
          <span>可以咨询经营分析方法、成本管控、盘点和内容运营。当前版本不会自动执行修改操作。</span>
        </div>
        <div ref="messageListRef" class="message-list" aria-live="polite">
          <div v-if="messages.length === 0" class="empty-state">
            <IconMessage />
            <strong>今天想了解什么？</strong>
            <span>选择一个常见问题，或直接在下方输入。</span>
            <div class="suggestions">
              <button v-for="item in suggestions" :key="item" type="button" @click="submitSuggestion(item)">{{ item }}</button>
            </div>
          </div>
          <div v-for="message in messages" :key="message.key" class="message-row" :class="message.role.toLowerCase()">
            <div class="message-bubble">
              <span class="message-role">{{ message.role === 'USER' ? '我' : '同庆楼 Agent' }}</span>
              <p v-if="message.role === 'USER'" class="user-message-content">{{ message.content }}</p>
              <div v-else class="agent-answer">
                <template v-for="(block, blockIndex) in parseAnswer(message.content)" :key="`${message.key}-${blockIndex}`">
                  <h4 v-if="block.type === 'heading'" class="answer-heading">
                    <template v-for="(segment, segmentIndex) in block.segments" :key="segmentIndex">
                      <strong v-if="segment.strong">{{ segment.text }}</strong>
                      <span v-else>{{ segment.text }}</span>
                    </template>
                  </h4>
                  <div v-else-if="block.type === 'ordered-item'" class="answer-list-item ordered">
                    <span class="answer-marker">{{ block.marker }}</span>
                    <p>
                      <template v-for="(segment, segmentIndex) in block.segments" :key="segmentIndex">
                        <strong v-if="segment.strong">{{ segment.text }}</strong>
                        <span v-else>{{ segment.text }}</span>
                      </template>
                    </p>
                  </div>
                  <div v-else-if="block.type === 'bullet-item'" class="answer-list-item bullet">
                    <span class="answer-marker" aria-hidden="true"></span>
                    <p>
                      <template v-for="(segment, segmentIndex) in block.segments" :key="segmentIndex">
                        <strong v-if="segment.strong">{{ segment.text }}</strong>
                        <span v-else>{{ segment.text }}</span>
                      </template>
                    </p>
                  </div>
                  <p v-else class="answer-paragraph">
                    <template v-for="(segment, segmentIndex) in block.segments" :key="segmentIndex">
                      <strong v-if="segment.strong">{{ segment.text }}</strong>
                      <span v-else>{{ segment.text }}</span>
                    </template>
                  </p>
                </template>
              </div>
              <div v-if="message.role === 'ASSISTANT' && message.suggestedReplies?.length" class="answer-replies">
                <button
                  v-for="reply in message.suggestedReplies"
                  :key="reply"
                  type="button"
                  :disabled="sending"
                  @click="submitSuggestion(reply)"
                >
                  {{ reply }}
                </button>
              </div>
            </div>
          </div>
          <div v-if="sending" class="message-row assistant">
            <div class="message-bubble loading-message"><a-spin :size="16" /><span>正在整理建议…</span></div>
          </div>
        </div>
        <div class="composer">
          <label for="agent-question">输入问题</label>
          <a-textarea
            id="agent-question"
            ref="composerRef"
            v-model="question"
            :max-length="1000"
            :auto-size="{ minRows: 3, maxRows: 6 }"
            :disabled="sending"
            show-word-limit
            placeholder="例如：如何降低门店食材损耗？"
            @keydown.enter.exact.prevent="send"
          />
          <div class="composer-footer">
            <span>Enter 发送，Shift + Enter 换行</span>
            <a-button type="primary" :loading="sending" :disabled="!question.trim()" @click="send">
              <template #icon><IconSend /></template>
              发送
            </a-button>
          </div>
        </div>
      </div>
    </a-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, inject, nextTick, ref } from 'vue';
import { Message } from '@arco-design/web-vue';
import { IconFile, IconMessage, IconRight, IconSend, IconUser } from '@arco-design/web-vue/es/icon';
import { useRouter } from 'vue-router';
import { askMerchantAgent } from '@tql-store/api';
import { useAppStore } from '@tql-store/auth';
import { APP_CONFIG_KEY } from '../context';

interface LocalMessage {
  key: string;
  role: 'USER' | 'ASSISTANT';
  content: string;
  suggestedReplies?: string[];
}

interface AnswerSegment {
  text: string;
  strong: boolean;
}

interface AnswerBlock {
  type: 'heading' | 'paragraph' | 'ordered-item' | 'bullet-item';
  marker?: string;
  segments: AnswerSegment[];
}

const config = inject(APP_CONFIG_KEY)!;
const store = useAppStore();
const router = useRouter();
const hour = new Date().getHours();
const greeting = computed(() => hour < 12 ? '早上好' : hour < 18 ? '下午好' : '晚上好');
const today = new Intl.DateTimeFormat('zh-CN', { year: 'numeric', month: 'long', day: 'numeric', weekday: 'long' }).format(new Date());
const isMerchant = computed(() => config.clientType === 'MERCHANT');
const agentVisible = ref(false);
const sending = ref(false);
const question = ref('');
const conversationId = ref<string>();
const messages = ref<LocalMessage[]>([]);
const messageListRef = ref<HTMLElement>();
const composerRef = ref<{ focus?: () => void }>();
const suggestions = ['如何降低门店食材损耗？', '盘点差异通常应该怎么排查？', '帮我设计本周短视频运营计划'];

function parseInlineMarkdown(value: string): AnswerSegment[] {
  const segments: AnswerSegment[] = [];
  const pattern = /\*\*(.+?)\*\*/g;
  let cursor = 0;
  let match: RegExpExecArray | null;

  while ((match = pattern.exec(value)) !== null) {
    if (match.index > cursor) segments.push({ text: value.slice(cursor, match.index), strong: false });
    segments.push({ text: match[1], strong: true });
    cursor = match.index + match[0].length;
  }
  if (cursor < value.length) segments.push({ text: value.slice(cursor), strong: false });
  return segments.length > 0 ? segments : [{ text: value, strong: false }];
}

function parseAnswer(content: string): AnswerBlock[] {
  return content
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter(Boolean)
    .map((line) => {
      const heading = line.match(/^#{1,4}\s+(.+)$/) || line.match(/^\*\*(.+?)\*\*[:：]?$/);
      if (heading) return { type: 'heading', segments: parseInlineMarkdown(heading[1]) } as AnswerBlock;

      const orderedItem = line.match(/^(\d+)[.、]\s*(.+)$/);
      if (orderedItem) {
        return { type: 'ordered-item', marker: orderedItem[1], segments: parseInlineMarkdown(orderedItem[2]) } as AnswerBlock;
      }

      const bulletItem = line.match(/^[-*•]\s+(.+)$/);
      if (bulletItem) return { type: 'bullet-item', segments: parseInlineMarkdown(bulletItem[1]) } as AnswerBlock;

      return { type: 'paragraph', segments: parseInlineMarkdown(line) } as AnswerBlock;
    });
}

function openAgent() {
  agentVisible.value = true;
}

async function focusComposer() {
  await nextTick();
  composerRef.value?.focus?.();
}

async function scrollToLatest() {
  await nextTick();
  if (messageListRef.value) messageListRef.value.scrollTop = messageListRef.value.scrollHeight;
}

function submitSuggestion(value: string) {
  question.value = value;
  void send();
}

async function send() {
  const content = question.value.trim();
  if (!content || sending.value) return;
  messages.value.push({ key: `user-${Date.now()}`, role: 'USER', content });
  question.value = '';
  sending.value = true;
  await scrollToLatest();
  try {
    const result = await askMerchantAgent({ conversationId: conversationId.value, message: content });
    conversationId.value = result.conversationId;
    messages.value.push({
      key: `assistant-${Date.now()}`,
      role: 'ASSISTANT',
      content: result.answer,
      suggestedReplies: result.suggestedReplies
    });
  } catch (error) {
    question.value = content;
    Message.error(error instanceof Error ? error.message : 'Agent 暂时无法回答，请稍后重试');
  } finally {
    sending.value = false;
    await scrollToLatest();
    await focusComposer();
  }
}
</script>

<style scoped>
.page { width: 100%; padding: 16px 20px 20px; }
.welcome-panel { display: flex; min-height: 142px; align-items: center; justify-content: space-between; margin-top: var(--tql-space-5); padding: var(--tql-space-6) var(--tql-space-8); background: var(--tql-bg-card); border: 1px solid var(--tql-border); border-radius: var(--tql-radius-card); }
.welcome-panel h1 { margin: 0 0 10px; font-size: 24px; font-weight: 600; }
.welcome-panel p { margin: 0; color: var(--tql-text-tertiary); }
.welcome-actions { display: flex; gap: var(--tql-space-3); }
.overview-strip { display: grid; margin-top: var(--tql-space-4); background: var(--tql-bg-card); border: 1px solid var(--tql-border); border-radius: var(--tql-radius-card); grid-template-columns: repeat(3, 1fr); }
.overview-strip div { display: flex; min-height: 92px; flex-direction: column; justify-content: center; padding: 20px 28px; border-right: 1px solid var(--tql-border); }
.overview-strip div:last-child { border-right: 0; }
.overview-strip span { margin-bottom: var(--tql-space-2); color: var(--tql-text-tertiary); font-size: 13px; }
.overview-strip strong { font-size: 18px; font-weight: 500; }
.guide-section { margin-top: var(--tql-space-4); padding: var(--tql-space-6) 28px var(--tql-space-3); background: var(--tql-bg-card); border: 1px solid var(--tql-border); border-radius: var(--tql-radius-card); }
.section-heading { display: flex; align-items: baseline; gap: 12px; }
.section-heading h2 { margin: 0; font-size: 17px; }
.section-heading p { margin: 0; color: var(--tql-text-tertiary); font-size: 12px; }
.guide-list { margin-top: 14px; }
.guide-list button { display: grid; width: 100%; min-height: 56px; align-items: center; padding: var(--tql-space-4) var(--tql-space-1); color: var(--tql-text-secondary); background: transparent; border: 0; border-bottom: 1px solid var(--tql-border-light); cursor: pointer; grid-template-columns: 36px 1fr 20px; text-align: left; }
.guide-list button:hover { color: var(--tql-primary); background: var(--tql-bg-highlight); }
.guide-list button > svg:first-child { font-size: 20px; }
.guide-list span { display: flex; flex-direction: column; gap: 5px; }
.guide-list strong { color: var(--tql-text-primary); font-size: 14px; font-weight: 500; }
.guide-list small { color: var(--tql-text-tertiary); }
.agent-shell { display: grid; height: calc(100vh - 94px); min-height: 0; grid-template-rows: auto minmax(0, 1fr) auto; gap: var(--tql-space-4); }
.agent-intro { display: flex; flex-direction: column; gap: var(--tql-space-1); padding: var(--tql-space-3) var(--tql-space-4); background: var(--tql-primary-subtle); border: 1px solid var(--tql-primary-border); border-radius: var(--tql-radius-card); }
.agent-intro strong { color: var(--tql-text-primary); font-weight: 500; }
.agent-intro span { color: var(--tql-text-secondary); font-size: 13px; line-height: 1.6; }
.message-list { min-height: 0; overflow-y: auto; padding: var(--tql-space-1); }
.empty-state { display: flex; min-height: 100%; align-items: center; justify-content: center; flex-direction: column; color: var(--tql-text-tertiary); text-align: center; }
.empty-state > svg { margin-bottom: var(--tql-space-3); color: var(--tql-primary); font-size: 32px; }
.empty-state strong { color: var(--tql-text-primary); font-size: 16px; }
.empty-state > span { margin-top: var(--tql-space-2); }
.suggestions { display: flex; width: 100%; flex-direction: column; gap: var(--tql-space-2); margin-top: var(--tql-space-5); }
.suggestions button { min-height: 44px; padding: var(--tql-space-2) var(--tql-space-4); color: var(--tql-text-secondary); background: var(--tql-bg-card); border: 1px solid var(--tql-border); border-radius: var(--tql-radius-control); cursor: pointer; text-align: left; }
.suggestions button:hover { color: var(--tql-primary); border-color: var(--tql-primary-border-strong); }
.message-row { display: flex; margin-bottom: var(--tql-space-4); }
.message-row.user { justify-content: flex-end; }
.message-bubble { max-width: 86%; padding: var(--tql-space-3) var(--tql-space-4); background: var(--tql-bg-subtle); border: 1px solid var(--tql-border); border-radius: var(--tql-radius-card); }
.user .message-bubble { background: var(--tql-primary-subtle); border-color: var(--tql-primary-border); }
.message-role { display: block; margin-bottom: var(--tql-space-1); color: var(--tql-text-tertiary); font-size: 12px; }
.user-message-content { margin: 0; color: var(--tql-text-primary); line-height: 1.7; white-space: pre-wrap; word-break: break-word; }
.agent-answer { color: var(--tql-text-primary); line-height: 1.7; word-break: break-word; }
.answer-heading { margin: var(--tql-space-5) 0 var(--tql-space-2); padding-bottom: var(--tql-space-2); color: var(--tql-primary); border-bottom: 1px solid var(--tql-border-light); font-size: 14px; font-weight: 600; }
.agent-answer > .answer-heading:first-child { margin-top: 0; }
.answer-paragraph { margin: 0 0 var(--tql-space-3); }
.answer-paragraph:last-child { margin-bottom: 0; }
.agent-answer strong { color: var(--tql-text-primary); font-weight: 600; }
.answer-list-item { display: grid; align-items: start; margin: 0 0 var(--tql-space-3); grid-template-columns: 24px minmax(0, 1fr); gap: var(--tql-space-2); }
.answer-list-item p { margin: 0; }
.answer-list-item.ordered .answer-marker { display: inline-flex; width: 24px; height: 24px; align-items: center; justify-content: center; color: var(--tql-primary); background: var(--tql-primary-subtle); border: 1px solid var(--tql-primary-border); border-radius: 50%; font-size: 12px; font-weight: 600; line-height: 1; }
.answer-list-item.bullet { margin-bottom: var(--tql-space-2); grid-template-columns: 8px minmax(0, 1fr); gap: var(--tql-space-2); }
.answer-list-item.bullet .answer-marker { width: 4px; height: 4px; margin-top: 10px; background: var(--tql-primary); border-radius: 50%; }
.answer-replies { display: flex; flex-wrap: wrap; gap: var(--tql-space-2); margin-top: var(--tql-space-4); padding-top: var(--tql-space-3); border-top: 1px solid var(--tql-border-light); }
.answer-replies button { min-height: 32px; padding: var(--tql-space-1) var(--tql-space-3); color: var(--tql-primary); background: var(--tql-bg-card); border: 1px solid var(--tql-primary-border); border-radius: var(--tql-radius-control); cursor: pointer; }
.answer-replies button:hover { background: var(--tql-primary-subtle); border-color: var(--tql-primary-border-strong); }
.answer-replies button:disabled { color: var(--tql-text-tertiary); cursor: not-allowed; opacity: 0.6; }
.loading-message { display: flex; align-items: center; gap: var(--tql-space-2); color: var(--tql-text-secondary); }
.composer { padding-top: var(--tql-space-3); border-top: 1px solid var(--tql-border); }
.composer label { display: block; margin-bottom: var(--tql-space-2); color: var(--tql-text-secondary); font-size: 13px; font-weight: 500; }
.composer-footer { display: flex; align-items: center; justify-content: space-between; gap: var(--tql-space-3); margin-top: var(--tql-space-2); }
.composer-footer > span { color: var(--tql-text-tertiary); font-size: 12px; }
@media (max-width: 720px) {
  .page { padding: var(--tql-page-padding); }
  .welcome-panel { min-height: 0; align-items: stretch; flex-direction: column; gap: var(--tql-space-4); margin-top: 0; padding: var(--tql-space-5); }
  .welcome-panel h1 { margin-bottom: var(--tql-space-2); font-size: 22px; }
  .welcome-panel p { line-height: 1.6; }
  .welcome-actions { flex-direction: column; }
  .welcome-actions :deep(.arco-btn) { width: 100%; min-height: 44px; }
  .overview-strip { grid-template-columns: 1fr; }
  .overview-strip div { min-height: 72px; padding: var(--tql-space-4) var(--tql-space-5); border-right: 0; border-bottom: 1px solid var(--tql-border); }
  .overview-strip div:last-child { border-bottom: 0; }
  .guide-section { padding: var(--tql-space-5); }
  .section-heading { align-items: flex-start; flex-direction: column; gap: var(--tql-space-1); }
  .composer-footer { align-items: flex-end; }
}
</style>
