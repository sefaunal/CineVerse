<script setup lang="ts">
definePageMeta({ layout: 'panel', middleware: 'admin' })
const { t } = useI18n()
useSeoMeta({ title: () => t('admin.pageTitle', { section: t('admin.genres') }), robots: 'noindex' })
</script>

<template><TermManager kind="genres" /></template>
