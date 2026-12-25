<template>
  <div v-if="total > 0" class="breakdown">
    <div class="bar" :title="tip">
      <div class="seg ucf" :style="{ width: pct(ucf) }"></div>
      <div class="seg icf" :style="{ width: pct(icf) }"></div>
      <div class="seg cb" :style="{ width: pct(cb) }"></div>
    </div>
    <div class="legend">
      <span class="item"><i class="dot ucf"></i>UCF {{ fmt(ucf) }}</span>
      <span class="item"><i class="dot icf"></i>ICF {{ fmt(icf) }}</span>
      <span class="item"><i class="dot cb"></i>CB {{ fmt(cb) }}</span>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  ucf: { type: Number, default: 0 },
  icf: { type: Number, default: 0 },
  cb: { type: Number, default: 0 }
})

const total = computed(() => (props.ucf || 0) + (props.icf || 0) + (props.cb || 0))

function pct(v) {
  return total.value > 0 ? ((v || 0) / total.value * 100).toFixed(2) + '%' : '0%'
}

function fmt(v) {
  return Number(v || 0).toFixed(3)
}

const tip = computed(
  () => `UCF 用户协同 ${fmt(props.ucf)} / ICF 物品协同 ${fmt(props.icf)} / CB 内容匹配 ${fmt(props.cb)}`
)
</script>

<style scoped>
.breakdown { margin-top: 10px; }
.bar { height: 8px; border-radius: 4px; overflow: hidden; display: flex; background: #ebeef5; cursor: default; }
.seg { height: 100%; transition: width .3s; }
.seg.ucf, .dot.ucf { background: #e6a23c; }
.seg.icf, .dot.icf { background: #67c23a; }
.seg.cb, .dot.cb { background: #409eff; }
.legend { margin-top: 4px; display: flex; gap: 12px; font-size: 12px; color: #909399; }
.item { display: inline-flex; align-items: center; gap: 4px; }
.dot { width: 8px; height: 8px; border-radius: 50%; display: inline-block; }
</style>
