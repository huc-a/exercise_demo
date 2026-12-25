<script setup lang="ts">
import { Search } from '@element-plus/icons-vue'
import { useSearchSuggest } from '../composables/useSearchSuggest'
import type { Category } from '@/types'

defineProps<{ categories: Category[]; categoryId: number | null }>()
const keyword = defineModel<string>('keyword', { required: true })
const emit = defineEmits<{
  selectCategory: [id: number | null]
  keywordInput: []
  search: []
}>()

// 搜索建议下拉：选中建议填入关键词并立即搜索；原输入防抖搜索行为不变
const { suggestions, open, activeIndex, onInput, onFocus, onFocusOut, onKeydown, select, close, clear } =
  useSearchSuggest({
    getKeyword: () => keyword.value,
    setKeyword: (value) => { keyword.value = value },
    onSearch: () => emit('search')
  })

function handleInput(): void {
  emit('keywordInput')
  onInput()
}

function handleClear(): void {
  clear()
  emit('search')
}

function handleSearchClick(): void {
  close()
  emit('search')
}
</script>

<template>
  <div class="toolbar">
    <div class="categories" role="group" aria-label="商品分类">
      <el-button
        :type="categoryId === null ? 'primary' : 'default'"
        :class="{ 'category-btn--active': categoryId === null }"
        :aria-pressed="categoryId === null"
        round
        @click="$emit('selectCategory', null)"
      >
        全部
      </el-button>
      <el-button
        v-for="cat in categories"
        :key="cat.id"
        :type="categoryId === cat.id ? 'primary' : 'default'"
        :class="{ 'category-btn--active': categoryId === cat.id }"
        :aria-pressed="categoryId === cat.id"
        round
        @click="$emit('selectCategory', cat.id)"
      >
        {{ cat.name }}
      </el-button>
    </div>
    <div class="search-box" @focusout="onFocusOut">
      <label class="visually-hidden" for="home-search">搜索商品</label>
      <el-input
        id="home-search"
        v-model="keyword"
        placeholder="搜索商品名称"
        clearable
        class="search-input"
        enterkeyhint="search"
        autocomplete="off"
        role="combobox"
        aria-autocomplete="list"
        aria-controls="home-suggest-list"
        :aria-expanded="open"
        :aria-activedescendant="activeIndex >= 0 ? `home-suggest-${activeIndex}` : undefined"
        @input="handleInput"
        @keydown="onKeydown"
        @focus="onFocus"
        @clear="handleClear"
      >
        <template #append>
          <el-button :icon="Search" aria-label="搜索" @click="handleSearchClick" />
        </template>
      </el-input>
      <ul
        v-if="open"
        id="home-suggest-list"
        class="suggest-list"
        role="listbox"
        aria-label="搜索建议"
      >
        <li
          v-for="(item, index) in suggestions"
          :id="`home-suggest-${index}`"
          :key="item"
          class="suggest-item"
          :class="{ 'suggest-item--active': index === activeIndex }"
          role="option"
          :aria-selected="index === activeIndex"
          @mousedown.prevent="select(item)"
          @mouseenter="activeIndex = index"
        >
          <el-icon class="suggest-icon" aria-hidden="true"><Search /></el-icon>
          <span class="suggest-text">{{ item }}</span>
        </li>
      </ul>
    </div>
  </div>
</template>

<style scoped lang="scss" src="../styles/HomeToolbar.scss"></style>
