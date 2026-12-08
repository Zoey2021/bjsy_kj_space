<template>
  <div class="mystery-page">
    <div class="topbar">
      <button type="button" class="back" @click="router.push(backTo)">← {{ backLabel }}</button>
      <div v-if="forTeacher" class="switch-row">
        <span>{{ typingOpen ? '学生端开放中' : '学生端已关闭' }}</span>
        <el-switch
          v-model="typingOpen"
          inline-prompt
          active-text="开"
          inactive-text="关"
          :loading="saving"
          @change="onSwitch"
        />
      </div>
    </div>
    <div v-if="closedForStudent" class="closed">
      <b>暂未开放</b>
      <p>老师还没有开放文字大作战。开放后，从科技空间再进来即可。</p>
    </div>
    <iframe
      v-else
      class="game-frame"
      title="文字大作战"
      src="/typing-battle/index.html?v=20261208a"
    />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getTypingBattleSettings, saveTeacherTypingBattleSettings } from '../../api'

const route = useRoute()
const router = useRouter()
const forTeacher = computed(() => route.path.startsWith('/teacher'))
const backTo = computed(() => (forTeacher.value ? '/teacher/tech-world' : '/student/tech-space'))
const backLabel = computed(() => (forTeacher.value ? '科技世界' : '科技空间'))
const typingOpen = ref(true)
const canPlay = ref(true)
const saving = ref(false)
const closedForStudent = computed(() => !forTeacher.value && canPlay.value === false)

const load = async () => {
  try {
    const res = await getTypingBattleSettings()
    typingOpen.value = res.data?.enabled !== false
    canPlay.value = res.data?.canPlay !== false
  } catch {
    typingOpen.value = true
    canPlay.value = true
  }
}

const onSwitch = async (val) => {
  saving.value = true
  try {
    const res = await saveTeacherTypingBattleSettings({ enabled: !!val })
    typingOpen.value = res.data?.enabled !== false
    ElMessage.success(val ? '已对学生开放文字大作战' : '已关闭，学生暂时无法进入')
  } catch {
    typingOpen.value = !val
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.mystery-page {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.back {
  border: 0;
  background: transparent;
  color: #4f46e5;
  font-weight: 700;
  font-size: 14px;
  cursor: pointer;
  font-family: inherit;
  padding: 0;
}
.switch-row {
  display: flex;
  align-items: center;
  gap: 10px;
  color: #4338ca;
  font-size: 13px;
  font-weight: 700;
}
.closed {
  flex: 1;
  min-height: 240px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  border-radius: 16px;
  background: #fff;
  color: #334155;
}
.closed b { font-size: 20px; color: #312e81; }
.closed p { margin: 0; color: #64748b; }
.game-frame {
  flex: 1;
  min-height: 0;
  width: 100%;
  border: 0;
  border-radius: 16px;
  background: #070b16;
}
</style>
