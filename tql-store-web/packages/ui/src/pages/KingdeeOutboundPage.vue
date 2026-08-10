<template>
  <div class="container kingdee-page">
    <div class="page-heading">
      <div><h2>金蝶出库单</h2><p>按门店与业务日期安全同步领料出库单，完整拉取后再原子替换本地数据。</p></div>
      <a-space>
        <a-button :loading="orgSyncing" @click="syncOrganizations">同步金蝶组织</a-button>
        <a-button type="primary" @click="openSync"><template #icon><IconSync/></template>同步出库单</a-button>
      </a-space>
    </div>

    <a-tabs v-model:active-key="activeTab" type="line" @change="tabChanged">
      <a-tab-pane key="bills" title="出库单数据">
        <a-card class="filter-card">
          <a-form :model="billQuery" layout="inline">
            <a-form-item label="门店"><a-select v-model="billQuery.storeId" allow-clear allow-search placeholder="全部门店" class="store-filter"><a-option v-for="store in stores" :key="store.id" :value="store.id">{{store.storeName}}</a-option></a-select></a-form-item>
            <a-form-item label="业务日期"><a-range-picker v-model="billDates" value-format="YYYY-MM-DD" class="date-filter"/></a-form-item>
            <a-form-item><a-input v-model="billQuery.keyword" allow-clear placeholder="单据编号/领用部门" class="keyword-filter" @press-enter="searchBills"/></a-form-item>
            <a-form-item><a-space><a-button type="primary" @click="searchBills"><template #icon><IconSearch/></template>查询</a-button><a-button @click="resetBills">重置</a-button></a-space></a-form-item>
          </a-form>
        </a-card>
        <a-card class="list-card">
          <a-table :columns="billColumns" :data="bills" :loading="billLoading" row-key="id" :pagination="false" :scroll="{x:1350}">
            <template #billNo="{record}"><strong>{{record.billNo}}</strong><div class="subtle">{{record.orgNumber}}</div></template>
            <template #amount="{record}">¥ {{Number(record.totalAmount||0).toFixed(2)}}</template>
            <template #status="{record}"><a-tag color="green">{{record.billStatusName||'已审核'}}</a-tag></template>
            <template #time="{record}">{{formatTime(record.auditTime)}}</template>
            <template #syncTime="{record}">{{formatTime(record.syncTime)}}</template>
            <template #empty><a-empty description="暂无金蝶出库单，请先创建同步任务"/></template>
          </a-table>
          <div class="pagination"><a-pagination v-model:current="billQuery.page" v-model:page-size="billQuery.pageSize" :total="billTotal" show-total show-page-size @change="loadBills" @page-size-change="billSizeChanged"/></div>
        </a-card>
      </a-tab-pane>

      <a-tab-pane key="history" title="同步历史">
        <a-card class="list-card history-card">
          <div class="history-toolbar"><span>每个门店、每个日期都是独立子任务，失败不会覆盖原有正式数据。</span><a-button type="text" @click="loadTasks"><template #icon><IconRefresh/></template>刷新</a-button></div>
          <a-table :columns="taskColumns" :data="tasks" :loading="taskLoading" row-key="id" :pagination="false">
            <template #id="{record}">#{{record.id}}</template>
            <template #range="{record}">{{record.rangeStart===record.rangeEnd?record.rangeStart:`${record.rangeStart} 至 ${record.rangeEnd}`}}</template>
            <template #progress="{record}"><a-progress :percent="record.totalItems?record.successItems/record.totalItems:0" size="small" class="task-progress"/><div class="subtle">成功 {{record.successItems}} / {{record.totalItems}}<span v-if="record.failedItems" class="danger">，失败 {{record.failedItems}}</span></div></template>
            <template #status="{record}"><a-tag :color="taskStatus(record.status).color">{{taskStatus(record.status).label}}</a-tag></template>
            <template #time="{record}">{{formatTime(record.createTime)}}</template>
            <template #actions="{record}"><a-link @click="showItems(record)">查看明细</a-link></template>
          </a-table>
          <div class="pagination"><a-pagination v-model:current="taskPage" :total="taskTotal" @change="loadTasks"/></div>
        </a-card>
      </a-tab-pane>
    </a-tabs>

    <a-modal v-model:visible="syncVisible" title="同步金蝶领料出库单" width="620px" :mask-closable="false" @ok="submitSync" :ok-loading="submitting">
      <a-alert type="info" show-icon class="sync-alert">任务在后台执行；每完成一个日期的一家门店，页面都会即时提示。</a-alert>
      <a-form :model="syncForm" layout="vertical">
        <a-form-item label="同步门店" required>
          <div class="store-selector">
            <div class="store-selector-actions">
              <a-space>
                <a-link :disabled="!stores.length || syncForm.storeIds.length === stores.length" @click="selectAllStores">全选</a-link>
                <a-link :disabled="!syncForm.storeIds.length" @click="clearSelectedStores">清空</a-link>
              </a-space>
              <span>已选 {{syncForm.storeIds.length}} / {{stores.length}} 家</span>
            </div>
            <a-select v-model="syncForm.storeIds" multiple allow-search placeholder="请选择门店" :max-tag-count="3">
              <a-option v-for="store in stores" :key="store.id" :value="store.id">{{store.storeName}} · {{store.orgNumber}}</a-option>
            </a-select>
          </div>
        </a-form-item>
        <a-form-item label="业务日期" required><a-range-picker v-model="syncForm.dateRange" value-format="YYYY-MM-DD" :allow-clear="false" class="full-width-control"/><template #extra>单次最多31天，将自动拆分为“门店 × 日期”子任务。</template></a-form-item>
      </a-form>
    </a-modal>

    <a-drawer v-model:visible="itemVisible" :width="760" :footer="false">
      <template #title>同步任务 #{{activeTask?.id}} 明细</template>
      <a-table :columns="itemColumns" :data="taskItems" row-key="id" :pagination="false" :scroll="{y:620}">
        <template #status="{record}"><a-tag :color="taskStatus(record.status).color">{{taskStatus(record.status).label}}</a-tag></template>
        <template #result="{record}"><span v-if="record.status==='SUCCESS'">保存 {{record.savedCount}} 条</span><span v-else-if="record.status==='RUNNING'">第 {{record.currentPage}} 页 / 已收 {{record.receivedCount}}</span><span v-else class="danger">{{record.errorMessage||'—'}}</span></template>
      </a-table>
    </a-drawer>
  </div>
</template>

<script setup lang="ts">
import {onBeforeUnmount,onMounted,reactive,ref} from 'vue';
import {Message,type TableColumnData} from '@arco-design/web-vue';
import {IconRefresh,IconSearch,IconSync} from '@arco-design/web-vue/es/icon';
import {createKingdeeOutboundTask,fetchKingdeeOutboundBills,fetchKingdeeOutboundStores,fetchKingdeeOutboundTaskItems,fetchKingdeeOutboundTasks,syncKingdeeOrganizations,type KingdeeOutboundBill,type KingdeeOutboundItem,type KingdeeOutboundTask,type KingdeeStoreOption} from '@tql-store/api';
const preview=import.meta.env.DEV&&new URLSearchParams(location.search).get('preview')==='1';
const activeTab=ref('bills'),stores=ref<KingdeeStoreOption[]>([]),bills=ref<KingdeeOutboundBill[]>([]),tasks=ref<KingdeeOutboundTask[]>([]),taskItems=ref<KingdeeOutboundItem[]>([]);
const billLoading=ref(false),taskLoading=ref(false),submitting=ref(false),orgSyncing=ref(false),syncVisible=ref(false),itemVisible=ref(false),billTotal=ref(0),taskTotal=ref(0),taskPage=ref(1),activeTask=ref<KingdeeOutboundTask>();
const today=new Date().toISOString().slice(0,10),billDates=ref<string[]>([]),syncForm=reactive({storeIds:[] as number[],dateRange:[today,today]});
const billQuery=reactive({storeId:undefined as number|undefined,keyword:'',page:1,pageSize:10});
let poller:ReturnType<typeof setInterval>|undefined;const notified=new Set<number>();
const billColumns:TableColumnData[]=[{title:'单据编号',slotName:'billNo',width:190},{title:'门店',dataIndex:'storeName',width:220},{title:'业务日期',dataIndex:'businessDate',width:120},{title:'状态',slotName:'status',width:100},{title:'领用部门',dataIndex:'departmentName',width:180},{title:'领用人',dataIndex:'requesterName',width:110},{title:'明细数',dataIndex:'entryCount',width:90},{title:'金额',slotName:'amount',width:120},{title:'审核时间',slotName:'time',width:180},{title:'同步时间',slotName:'syncTime',width:180}];
const taskColumns:TableColumnData[]=[{title:'任务',slotName:'id',width:90},{title:'日期范围',slotName:'range',width:220},{title:'执行进度',slotName:'progress',width:220},{title:'状态',slotName:'status',width:120},{title:'操作人',dataIndex:'creatorName',width:120},{title:'创建时间',slotName:'time',width:180},{title:'操作',slotName:'actions',width:100}];
const itemColumns:TableColumnData[]=[{title:'日期',dataIndex:'businessDate',width:120},{title:'门店',dataIndex:'storeName',width:220},{title:'金蝶编码',dataIndex:'orgNumber',width:140},{title:'状态',slotName:'status',width:100},{title:'结果',slotName:'result'}];
const previewStores=[{id:11006,storeCode:'1020101008',storeName:'同庆楼合肥马鞍山路店',orgNumber:'BU1020101008'},{id:11007,storeCode:'1020101007',storeName:'同庆楼合肥庐州府店',orgNumber:'BU1020101007'}];
onMounted(async()=>{if(preview)stores.value=previewStores;else try{stores.value=await fetchKingdeeOutboundStores()}catch(e){Message.error(errorText(e,'门店加载失败'))}await Promise.all([loadBills(),loadTasks()]);poller=setInterval(poll,2500)});
onBeforeUnmount(()=>poller&&clearInterval(poller));
function tabChanged(){activeTab.value==='bills'?loadBills():loadTasks()}
async function loadBills(){billLoading.value=true;try{if(preview){bills.value=[];billTotal.value=0}else{const r=await fetchKingdeeOutboundBills({...billQuery,startDate:billDates.value[0],endDate:billDates.value[1]});bills.value=r.records;billTotal.value=r.total}}catch(e){Message.error(errorText(e,'出库单加载失败'))}finally{billLoading.value=false}}
async function loadTasks(){taskLoading.value=true;try{if(preview){tasks.value=[];taskTotal.value=0}else{const r=await fetchKingdeeOutboundTasks(taskPage.value);tasks.value=r.records;taskTotal.value=r.total}}catch(e){Message.error(errorText(e,'同步历史加载失败'))}finally{taskLoading.value=false}}
function searchBills(){billQuery.page=1;loadBills()}function resetBills(){billQuery.storeId=undefined;billQuery.keyword='';billDates.value=[];searchBills()}function billSizeChanged(v:number){billQuery.pageSize=v;billQuery.page=1;loadBills()}
function openSync(){syncForm.storeIds=[];syncForm.dateRange=[today,today];syncVisible.value=true}
function selectAllStores(){syncForm.storeIds=stores.value.map(store=>store.id)}
function clearSelectedStores(){syncForm.storeIds=[]}
async function syncOrganizations(){orgSyncing.value=true;try{const count=await syncKingdeeOrganizations();stores.value=await fetchKingdeeOutboundStores();Message.success(`金蝶组织同步完成，共 ${count} 条`)}catch(e){Message.error(errorText(e,'金蝶组织同步失败'))}finally{orgSyncing.value=false}}
async function submitSync(){if(!syncForm.storeIds.length)return Message.warning('请选择同步门店');submitting.value=true;try{if(preview){Message.success('预览模式：同步任务已创建');syncVisible.value=false;return}const id=await createKingdeeOutboundTask({storeIds:syncForm.storeIds,startDate:syncForm.dateRange[0],endDate:syncForm.dateRange[1]});syncVisible.value=false;activeTab.value='history';Message.success(`同步任务 #${id} 已创建`);await loadTasks()}catch(e){Message.error(errorText(e,'任务创建失败'))}finally{submitting.value=false}}
async function showItems(task:KingdeeOutboundTask){activeTask.value=task;taskItems.value=preview?[]:await fetchKingdeeOutboundTaskItems(task.id);taskItems.value.filter(i=>i.status==='SUCCESS'||i.status==='FAILED').forEach(i=>notified.add(i.id));itemVisible.value=true}
async function poll(){if(preview)return;const running=tasks.value.filter(t=>t.status==='PENDING'||t.status==='RUNNING');for(const task of running){const items=await fetchKingdeeOutboundTaskItems(task.id);for(const item of items){if(notified.has(item.id))continue;if(item.status==='SUCCESS'){notified.add(item.id);Message.success(`${item.businessDate} · ${item.storeName} 同步完成，保存 ${item.savedCount} 条`)}else if(item.status==='FAILED'){notified.add(item.id);Message.error(`${item.businessDate} · ${item.storeName} 同步失败`)} }if(activeTask.value?.id===task.id)taskItems.value=items}if(running.length){await loadTasks();await loadBills()}}
function taskStatus(v:string){const statusMap:Record<string,{label:string;color:string}>={PENDING:{label:'等待执行',color:'gray'},RUNNING:{label:'执行中',color:'blue'},SUCCESS:{label:'成功',color:'green'},PARTIAL_SUCCESS:{label:'部分成功',color:'orange'},FAILED:{label:'失败',color:'red'}};return statusMap[v]||{label:v,color:'gray'}}
function formatTime(v?:string){return v?v.replace('T',' ').slice(0,19):'—'}function errorText(e:unknown,f:string){return e instanceof Error?e.message:f}
</script>

<style scoped>
.container{width:100%;padding:16px 20px 24px}.page-heading{display:flex;align-items:center;justify-content:space-between;margin-bottom:8px}.page-heading h2{margin:0 0 6px;font-size:22px}.page-heading p{margin:0;color:var(--tql-text-tertiary)}.filter-card,.list-card{border-color:var(--tql-border);box-shadow:none}.filter-card{margin:4px 0 14px}.history-card{margin-top:4px}.store-filter{width:230px}.date-filter{width:260px}.keyword-filter{width:220px}.task-progress{width:150px}.full-width-control{width:100%}.pagination{display:flex;justify-content:flex-end;padding-top:16px}.subtle{margin-top:3px;color:var(--tql-text-tertiary);font-size:12px}.danger{color:rgb(var(--danger-6))}.history-toolbar{display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;color:var(--tql-text-tertiary)}.sync-alert{margin-bottom:18px}.store-selector{width:100%}.store-selector-actions{display:flex;align-items:center;justify-content:space-between;margin-bottom:8px;color:var(--tql-text-tertiary);font-size:12px}:deep(.arco-table-th){background:var(--tql-bg-subtle)}
</style>
