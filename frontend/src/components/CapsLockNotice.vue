<script setup lang="ts">
defineProps<{ show: boolean }>()
</script>

<template>
  <p v-if="show" class="mt-1 flex items-center gap-1 text-xs font-medium text-amber-700" role="status">
    <span aria-hidden="true">⇪</span> Caps Lock이 켜져 있습니다
  </p>
</template>
