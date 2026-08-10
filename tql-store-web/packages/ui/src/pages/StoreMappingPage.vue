<template>
  <div class="container mapping-page">
    <div class="page-heading">
      <h2>门店映射</h2>
      <p>维护系统门店与金蝶业务单元、人力管家组织的一对一关系，绑定结果仅保存在本地 SaaS。</p>
    </div>

    <a-card class="search-card">
      <a-form :model="query" layout="inline">
        <a-form-item label="门店搜索">
          <a-input v-model="query.keyword" allow-clear placeholder="系统门店、金蝶组织或人力管家组织"
            class="keyword-filter" @press-enter="search"/>
        </a-form-item>
        <a-form-item label="绑定状态">
          <a-select v-model="query.bound" allow-clear placeholder="全部状态" class="status-filter">
            <a-option :value="true">已绑定</a-option>
            <a-option :value="false">未绑定</a-option>
          </a-select>
        </a-form-item>
        <a-form-item>
          <a-space>
            <a-button type="primary" @click="search"><template #icon><IconSearch/></template>查询</a-button>
            <a-button @click="reset"><template #icon><IconRefresh/></template>重置</a-button>
          </a-space>
        </a-form-item>
      </a-form>
    </a-card>

    <a-card class="list-card">
      <div class="toolbar">
        <span>共 {{total}} 家系统门店</span>
        <a-button type="text" @click="load"><template #icon><IconRefresh/></template>刷新</a-button>
      </div>
      <a-table :columns="columns" :data="records" :loading="loading" row-key="systemStoreId"
        :pagination="false" :scroll="{x:1400}">
        <template #store="{record}">
          <strong>{{record.systemStoreName}}</strong>
          <div class="subtle">{{record.systemStoreCode || '无门店编码'}}</div>
        </template>
        <template #kingdee="{record}">
          <template v-if="record.kingdeeOrgId">
            <strong>{{record.kingdeeOrgName}}</strong>
            <div class="subtle">{{record.kingdeeOrgNumber}}</div>
          </template>
          <a-tag v-else color="gray">未绑定</a-tag>
        </template>
        <template #hrOrg="{record}">
          <template v-if="record.hrOrgId">
            <strong>{{record.hrOrgName}}</strong>
            <div class="subtle">{{record.hrOrgCode || '无组织编码'}}</div>
          </template>
          <a-tag v-else color="gray">未绑定</a-tag>
        </template>
        <template #status="{record}">
          <a-tag :color="record.mappingId ? 'green' : 'orange'">{{record.mappingId ? '已绑定' : '待绑定'}}</a-tag>
        </template>
        <template #time="{record}">{{formatTime(record.updateTime)}}</template>
        <template #actions="{record}">
          <a-space :size="10" wrap>
            <a-link @click="openBind(record)">{{record.mappingId ? '修改绑定' : '绑定'}}</a-link>
            <a-popconfirm v-if="record.kingdeeOrgId" content="确认解除金蝶业务单元绑定吗？"
              type="warning" @ok="unbindKingdee(record)">
              <a-link status="danger">解绑金蝶</a-link>
            </a-popconfirm>
            <a-popconfirm v-if="record.hrOrgId" content="确认解除人力管家组织绑定吗？"
              type="warning" @ok="unbindHrOrg(record)">
              <a-link status="danger">解绑人力管家</a-link>
            </a-popconfirm>
          </a-space>
        </template>
      </a-table>
      <div class="pagination">
        <a-pagination v-model:current="query.page" v-model:page-size="query.pageSize" :total="total"
          show-total show-page-size @change="load" @page-size-change="pageSizeChanged"/>
      </div>
    </a-card>

    <a-modal v-model:visible="bindVisible" title="门店映射绑定" :mask-closable="false"
      :ok-loading="saving" @ok="saveBind">
      <a-descriptions :column="1" bordered size="small" class="shop-summary">
        <a-descriptions-item label="系统门店">{{active?.systemStoreName}}</a-descriptions-item>
        <a-descriptions-item label="门店编码">{{active?.systemStoreCode || '—'}}</a-descriptions-item>
      </a-descriptions>
      <a-form :model="bindModel" layout="vertical">
        <a-form-item label="金蝶业务单元">
          <a-select v-model="bindModel.kingdeeOrgId" allow-search allow-clear placeholder="输入组织名称或编码搜索"
            :loading="kingdeeLoading" @search="searchKingdee">
            <a-option v-for="option in kingdeeOptions" :key="option.id" :value="option.id"
              :disabled="option.bound && option.id !== active?.kingdeeOrgId">
              {{option.orgName}} · {{option.orgNumber}}{{option.bound && option.id !== active?.kingdeeOrgId ? '（已绑定）' : ''}}
            </a-option>
          </a-select>
        </a-form-item>
        <a-form-item label="人力管家组织">
          <a-select v-model="bindModel.hrOrgId" allow-search allow-clear placeholder="输入组织名称或编码搜索"
            :loading="hrLoading" @search="searchHrOrg">
            <a-option v-for="option in hrOrgOptions" :key="option.id" :value="option.id"
              :disabled="option.bound && option.id !== active?.hrOrgId">
              {{option.orgName}} · {{option.orgCode || '无组织编码'}}{{option.bound && option.id !== active?.hrOrgId ? '（已绑定）' : ''}}
            </a-option>
          </a-select>
        </a-form-item>
        <div class="bind-tip">同一金蝶业务单元或人力管家组织只能绑定一家系统门店，至少选择其中一个。</div>
      </a-form>
    </a-modal>
  </div>
</template>

<script setup lang="ts">
import {onMounted,reactive,ref} from 'vue';
import {Message,type TableColumnData} from '@arco-design/web-vue';
import {IconRefresh,IconSearch} from '@arco-design/web-vue/es/icon';
import {bindStoreMapping,fetchHrOrgMappingOptions,fetchKingdeeMappingOptions,fetchStoreMappings,
  unbindHrStoreMapping,unbindStoreMapping,
  type HrOrgMappingOption,type KingdeeMappingOption,type StoreMappingItem} from '@tql-store/api';

const query=reactive({keyword:'',bound:undefined as boolean|undefined,page:1,pageSize:10});
const preview=import.meta.env.DEV&&new URLSearchParams(location.search).get('preview')==='1';
const previewRecords:StoreMappingItem[]=[
  {systemStoreId:1,systemStoreCode:'76927618',systemStoreName:'同庆楼合肥马鞍山路店'},
  {systemStoreId:2,systemStoreCode:'1061',systemStoreName:'庆小菜（徽州府店）',
    mappingId:1,kingdeeOrgId:101,kingdeeOrgNumber:'BU1010010007',kingdeeOrgName:'同庆楼合肥马鞍山路店',
    hrOrgId:2,hrOrgCode:'1020101008',hrOrgName:'同庆楼合肥马鞍山路店',
    operatorName:'商家管理员',updateTime:'2026-07-31T08:30:00'}
];
const records=ref<StoreMappingItem[]>([]),total=ref(0),loading=ref(false);
const bindVisible=ref(false),saving=ref(false),kingdeeLoading=ref(false),hrLoading=ref(false);
const active=ref<StoreMappingItem>();
const bindModel=reactive({kingdeeOrgId:undefined as number|undefined,hrOrgId:undefined as number|undefined});
const kingdeeOptions=ref<KingdeeMappingOption[]>([]),hrOrgOptions=ref<HrOrgMappingOption[]>([]);
let kingdeeTimer:ReturnType<typeof setTimeout>|undefined,hrTimer:ReturnType<typeof setTimeout>|undefined;
const columns:TableColumnData[]=[
  {title:'系统门店',slotName:'store',width:280},
  {title:'金蝶业务单元',slotName:'kingdee',width:320},
  {title:'人力管家组织',slotName:'hrOrg',width:320},
  {title:'状态',slotName:'status',width:100},
  {title:'操作人',dataIndex:'operatorName',width:120},
  {title:'更新时间',slotName:'time',width:170},
  {title:'操作',slotName:'actions',width:230,fixed:'right'}
];
onMounted(load);
async function load(){
  loading.value=true;
  try{
    if(preview){records.value=previewRecords;total.value=previewRecords.length;return}
    const result=await fetchStoreMappings(query);records.value=result.records;total.value=result.total;
  }catch(error){Message.error(errorText(error,'门店映射加载失败'))}finally{loading.value=false}
}
function search(){query.page=1;load()}
function reset(){query.keyword='';query.bound=undefined;query.page=1;load()}
function pageSizeChanged(size:number){query.pageSize=size;query.page=1;load()}
async function openBind(record:StoreMappingItem){
  active.value=record;
  bindModel.kingdeeOrgId=record.kingdeeOrgId;bindModel.hrOrgId=record.hrOrgId;
  bindVisible.value=true;await Promise.all([loadKingdeeOptions(''),loadHrOrgOptions('')]);
}
function searchKingdee(value:string){if(kingdeeTimer)clearTimeout(kingdeeTimer);kingdeeTimer=setTimeout(()=>loadKingdeeOptions(value),300)}
function searchHrOrg(value:string){if(hrTimer)clearTimeout(hrTimer);hrTimer=setTimeout(()=>loadHrOrgOptions(value),300)}
async function loadKingdeeOptions(keyword=''){
  kingdeeLoading.value=true;
  try{
    if(preview){
      kingdeeOptions.value=[
        {id:101,orgNumber:'BU1010010007',orgName:'同庆楼合肥马鞍山路店',bound:true},
        {id:102,orgNumber:'BU1010010015',orgName:'合肥明珠喜来登酒店',bound:false}
      ];return;
    }
    kingdeeOptions.value=await fetchKingdeeMappingOptions(keyword);
    if(active.value?.kingdeeOrgId&&!kingdeeOptions.value.some(option=>option.id===active.value?.kingdeeOrgId)){
      const current=await fetchKingdeeMappingOptions(active.value.kingdeeOrgNumber||'');
      kingdeeOptions.value=[...current,...kingdeeOptions.value];
    }
  }finally{kingdeeLoading.value=false}
}
async function loadHrOrgOptions(keyword=''){
  hrLoading.value=true;
  try{
    if(preview){
      hrOrgOptions.value=[
        {id:2,orgCode:'1020101008',orgName:'同庆楼合肥马鞍山路店',bound:true},
        {id:5,orgCode:'1030101015',orgName:'合肥明珠富茂国际酒店',bound:false}
      ];return;
    }
    hrOrgOptions.value=await fetchHrOrgMappingOptions(keyword);
    if(active.value?.hrOrgId&&!hrOrgOptions.value.some(option=>option.id===active.value?.hrOrgId)){
      const current=await fetchHrOrgMappingOptions(active.value.hrOrgCode||'');
      hrOrgOptions.value=[...current,...hrOrgOptions.value];
    }
  }finally{hrLoading.value=false}
}
async function saveBind(){
  if(!active.value)return;
  if(!bindModel.kingdeeOrgId&&!bindModel.hrOrgId)return Message.warning('请至少绑定金蝶业务单元或人力管家组织');
  saving.value=true;
  try{
    if(!preview)await bindStoreMapping(active.value.systemStoreId,{
      kingdeeOrgId:bindModel.kingdeeOrgId||undefined,
      hrOrgId:bindModel.hrOrgId||undefined
    });
    Message.success('门店绑定成功');bindVisible.value=false;await load();
  }catch(error){Message.error(errorText(error,'绑定失败'))}finally{saving.value=false}
}
async function unbindKingdee(record:StoreMappingItem){
  try{
    if(!preview)await unbindStoreMapping(record.systemStoreId);
    Message.success('已解除金蝶业务单元绑定');await load();
  }catch(error){Message.error(errorText(error,'解绑失败'))}
}
async function unbindHrOrg(record:StoreMappingItem){
  try{
    if(!preview)await unbindHrStoreMapping(record.systemStoreId);
    Message.success('已解除人力管家组织绑定');await load();
  }catch(error){Message.error(errorText(error,'解绑失败'))}
}
function formatTime(value?:string){return value?value.replace('T',' ').slice(0,19):'—'}
function errorText(error:unknown,fallback:string){return error instanceof Error?error.message:fallback}
</script>

<style scoped>
.container{width:100%;padding:16px 20px 24px}.page-heading{margin-bottom:14px}.page-heading h2{margin:0 0 6px;font-size:22px}.page-heading p{margin:0;color:var(--tql-text-tertiary)}.search-card,.list-card{border-color:var(--tql-border);box-shadow:none}.search-card{margin-bottom:14px}.keyword-filter{width:320px}.status-filter{width:160px}.toolbar{display:flex;align-items:center;justify-content:space-between;margin-bottom:12px;color:var(--tql-text-tertiary)}.subtle{margin-top:4px;color:var(--tql-text-tertiary);font-size:12px}.pagination{display:flex;justify-content:flex-end;padding-top:16px}.shop-summary{margin-bottom:18px}.bind-tip{color:var(--tql-text-tertiary);font-size:12px;margin-top:2px}:deep(.arco-table-th){background:var(--tql-bg-subtle)}
</style>
