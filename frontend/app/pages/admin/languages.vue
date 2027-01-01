<script setup lang="ts">
definePageMeta({ layout: 'panel', middleware: 'admin' })
const { t } = useI18n()
useSeoMeta({ title: () => t('admin.pageTitle', { section: t('admin.languages') }), robots: 'noindex' })
</script>

<template><TermManager kind="languages" /></template>
