<script setup>
// 轻量图标集：全部内联 SVG，不引外部图标库
defineProps({
  name: { type: String, required: true },
  size: { type: [Number, String], default: 18 }
});

const paths = {
  overview:
    '<rect x="3" y="3" width="7" height="7" rx="2"/><rect x="14" y="3" width="7" height="7" rx="2"/><rect x="3" y="14" width="7" height="7" rx="2"/><rect x="14" y="14" width="7" height="7" rx="2"/>',
  farm:
    '<path d="M12 21v-7"/><path d="M12 14c0-3.3-2.7-6-6-6 0 3.3 2.7 6 6 6z"/><path d="M12 14c0-3.9 3.1-7 7-7 0 3.9-3.1 7-7 7z"/>',
  device:
    '<rect x="5" y="5" width="14" height="14" rx="3"/><rect x="9" y="9" width="6" height="6" rx="1.5"/><path d="M9 2v3M15 2v3M9 19v3M15 19v3M2 9h3M2 15h3M19 9h3M19 15h3"/>',
  data:
    '<path d="M4 4v16h16"/><path d="M7.5 15.5l3.5-4.5 3 3 4.5-6"/>',
  alert:
    '<path d="M18 8a6 6 0 10-12 0c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.7 21a2 2 0 01-3.4 0"/>',
  market:
    '<circle cx="9" cy="20" r="1.4"/><circle cx="18" cy="20" r="1.4"/><path d="M2 3h3l2.6 12.4a2 2 0 002 1.6h8.8a2 2 0 002-1.6L22 7H6"/>',
  logout:
    '<path d="M9 21H5a2 2 0 01-2-2V5a2 2 0 012-2h4"/><path d="M16 17l5-5-5-5"/><path d="M21 12H9"/>',
  money:
    '<path d="M12 2v20"/><path d="M17 6H9.5a3 3 0 000 6h5a3 3 0 010 6H6.5"/>',
  box:
    '<path d="M21 16V8.5L12 3.5 3 8.5V16l9 5 9-5z"/><path d="M3.4 8.2L12 12.8l8.6-4.6"/><path d="M12 12.8V21"/>',
  clock:
    '<circle cx="12" cy="12" r="9"/><path d="M12 7.5V12l3.2 2"/>',
  user:
    '<circle cx="12" cy="8" r="3.6"/><path d="M4.5 20a7.5 7.5 0 0115 0"/>',
  leaf:
    '<path d="M20 4c-8 0-13 4-13 10 0 2 .7 3.7 2 5"/><path d="M9 19c6 0 11-4 11-11 0-1.4-.2-2.7-.6-4"/>'
};
</script>

<template>
  <svg
    :width="size"
    :height="size"
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    stroke-width="1.7"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
    v-html="paths[name] || ''"
  />
</template>
