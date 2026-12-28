<script setup>
defineProps({
  label: { type: String, required: true },
  value: { type: [String, Number], default: '-' },
  unit: { type: String, default: '' }
});
</script>

<template>
  <div class="card">
    <div class="k">{{ label }}</div>
    <div class="v">{{ value }}<small v-if="unit">{{ unit }}</small></div>
  </div>
</template>
