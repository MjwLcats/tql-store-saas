<template>
  <div class="store-page">
    <header class="page-header">
      <div>
        <h2>系统门店</h2>
        <p>统一维护业务系统使用的门店，可从哗啦啦导入，也可手工创建。</p>
      </div>
      <a-button type="primary" @click="openCreate">
        <template #icon><IconPlus /></template>新建门店
      </a-button>
    </header>

    <a-card class="search-card">
      <a-form :model="query" layout="inline">
        <a-form-item label="门店搜索">
          <a-input v-model="query.keyword" placeholder="门店名称、编码或负责人" allow-clear @press-enter="search" />
        </a-form-item>
        <a-form-item label="数据来源">
          <a-select v-model="query.sourceType" placeholder="全部来源" allow-clear>
            <a-option value="HUALALA">哗啦啦</a-option>
            <a-option value="MANUAL">手工创建</a-option>
          </a-select>
        </a-form-item>
        <a-form-item label="状态">
          <a-select v-model="query.status" placeholder="全部状态" allow-clear>
            <a-option :value="1">启用</a-option>
            <a-option :value="0">停用</a-option>
          </a-select>
        </a-form-item>
        <a-form-item>
          <a-space>
            <a-button type="primary" @click="search"><template #icon><IconSearch /></template>查询</a-button>
            <a-button @click="reset"><template #icon><IconRefresh /></template>重置</a-button>
          </a-space>
        </a-form-item>
      </a-form>
    </a-card>

    <a-card class="list-card">
      <div class="table-toolbar">
        <span>共 {{ total }} 家系统门店</span>
        <a-button type="text" @click="load"><template #icon><IconRefresh /></template>刷新</a-button>
      </div>
      <a-table row-key="id" :columns="columns" :data="records" :loading="loading"
               :pagination="false" :scroll="{ x: 1250 }">
        <template #store="{ record }">
          <div class="store-cell">
            <strong>{{ record.storeName }}</strong>
          </div>
        </template>
        <template #source="{ record }">
          <a-tag :color="record.sourceType === 'HUALALA' ? 'arcoblue' : 'gray'">
            {{ record.sourceType === 'HUALALA' ? '哗啦啦' : '手工创建' }}
          </a-tag>
        </template>
        <template #manager="{ record }">
          <div v-if="record.managerName" class="manager-cell">
            <span>{{ record.managerName }}</span>
            <small>{{ record.managerPhone || '未登记手机号' }}</small>
          </div>
          <span v-else class="muted">未设置</span>
        </template>
        <template #status="{ record }">
          <a-badge :status="record.status === 1 ? 'success' : 'normal'"
                   :text="record.status === 1 ? '启用' : '停用'" />
        </template>
        <template #actions="{ record }">
          <a-space>
            <a-link @click="openEdit(record)">编辑</a-link>
            <a-popconfirm content="确认删除该系统门店吗？删除后不可恢复。" type="warning"
                          @ok="remove(record)">
              <a-link status="danger">删除</a-link>
            </a-popconfirm>
          </a-space>
        </template>
      </a-table>
      <div class="pagination">
        <a-pagination v-model:current="query.page" v-model:page-size="query.pageSize"
                      :total="total" show-total show-jumper show-page-size
                      :page-size-options="[10,20,50,100]"
                      @change="load" @page-size-change="pageSizeChanged" />
      </div>
    </a-card>

    <a-drawer v-model:visible="visible" :title="editingId ? '编辑系统门店' : '新建系统门店'"
              :width="720" :mask-closable="false" unmount-on-close>
      <a-form ref="formRef" :model="form" :rules="rules" layout="vertical">
        <a-alert class="source-tip">
          从哗啦啦选择时，门店编码、名称、城市、地址和电话会复制到本地；后续业务只使用本地系统门店。
        </a-alert>
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item field="sourceType" label="创建方式">
              <a-radio-group v-model="form.sourceType" @change="sourceChanged">
                <a-radio value="HUALALA">从哗啦啦选择</a-radio>
                <a-radio value="MANUAL">手工创建</a-radio>
              </a-radio-group>
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item field="managerUserId" label="门店负责人">
              <a-select v-model="form.managerUserId" placeholder="请选择负责人" allow-clear allow-search
                        :loading="managerLoading" @search="searchManagers">
                <a-option v-for="item in managers" :key="item.id" :value="item.id">
                  {{ item.name }}<span v-if="item.phone"> · {{ item.phone }}</span>
                </a-option>
              </a-select>
            </a-form-item>
          </a-col>
          <a-col v-if="form.sourceType === 'HUALALA'" :span="24">
            <a-form-item field="hllShopId" label="哗啦啦门店">
              <a-select v-model="form.hllShopId" placeholder="输入哗啦啦门店名称或编码搜索"
                        allow-search :filter-option="false" :loading="hllLoading"
                        @search="searchHll" @change="hllChanged">
                <a-option v-for="item in hllOptions" :key="item.id" :value="item.id">
                  {{ item.shopName }} · {{ item.externalShopId }}
                </a-option>
              </a-select>
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item field="storeCode" label="门店编码">
              <a-input v-model="form.storeCode"
                       placeholder="请输入唯一门店编码" :max-length="64" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item field="storeName" label="门店名称">
              <a-input v-model="form.storeName"
                       placeholder="请输入门店名称" :max-length="120" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item field="cityName" label="所在城市">
              <a-input v-model="form.cityName" placeholder="请输入城市" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item field="contactPhone" label="门店电话">
              <a-input v-model="form.contactPhone" placeholder="请输入联系电话" />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item field="address" label="门店地址">
              <a-input v-model="form.address" placeholder="请输入详细地址" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item field="parentId" label="上级门店">
              <a-select v-model="form.parentId" placeholder="无上级" allow-clear allow-search>
                <a-option v-for="item in parentOptions" :key="item.id" :value="item.id">
                  {{ item.storeName }} · {{ item.storeCode }}
                </a-option>
              </a-select>
            </a-form-item>
          </a-col>
          <a-col :span="6">
            <a-form-item field="sortOrder" label="显示顺序">
              <a-input-number v-model="form.sortOrder" :min="0" :max="9999" />
            </a-form-item>
          </a-col>
          <a-col :span="6">
            <a-form-item field="status" label="状态">
              <a-switch v-model="form.status" :checked-value="1" :unchecked-value="0"
                        checked-text="启用" unchecked-text="停用" />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
      <template #footer>
        <a-space>
          <a-button @click="visible=false">取消</a-button>
          <a-button type="primary" :loading="saving" @click="submit">保存</a-button>
        </a-space>
      </template>
    </a-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { Message, type FormInstance, type TableColumnData } from '@arco-design/web-vue';
import { IconPlus, IconRefresh, IconSearch } from '@arco-design/web-vue/es/icon';
import {
  createSystemStore, deleteSystemStore, fetchHllShopOptions, fetchStoreManagerOptions, fetchSystemStores,
  updateSystemStore, type HllShopOption, type StoreManagerOption,
  type SystemStoreItem, type SystemStoreSavePayload
} from '@tql-store/api';

const preview = import.meta.env.DEV && new URLSearchParams(location.search).get('preview') === '1';
const loading=ref(false),saving=ref(false),visible=ref(false),hllLoading=ref(false),managerLoading=ref(false);
const formRef=ref<FormInstance>(),editingId=ref<number>(),total=ref(0);
const records=ref<SystemStoreItem[]>([]),hllOptions=ref<HllShopOption[]>([]),managers=ref<StoreManagerOption[]>([]);
const query=reactive<{keyword:string;status?:number;sourceType?:string;page:number;pageSize:number}>({keyword:'',page:1,pageSize:10});
const emptyForm=():SystemStoreSavePayload=>({sourceType:'HUALALA',storeCode:'',storeName:'',status:1,sortOrder:0});
const form=reactive<SystemStoreSavePayload>(emptyForm());
let hllTimer:number|undefined,managerTimer:number|undefined;
const previewRecords:SystemStoreItem[]=[
  {id:1,parentId:0,storeCode:'76927618',storeName:'同庆楼合肥马鞍山路店',sourceType:'HUALALA',hllShopId:70,
   managerUserId:1,managerName:'张店长',managerPhone:'13800000000',cityName:'合肥',address:'庐阳区',
   contactPhone:'0551-12345678',status:1,sortOrder:10,createTime:'2026-07-31',updateTime:'2026-07-31'},
  {id:2,parentId:0,storeCode:'LOCAL-001',storeName:'培训测试门店',sourceType:'MANUAL',
   cityName:'合肥',status:0,sortOrder:20,createTime:'2026-07-31',updateTime:'2026-07-31'}
];
const columns:TableColumnData[]=[
  {title:'门店名称',slotName:'store',width:220},{title:'门店编码',dataIndex:'storeCode',width:140},
  {title:'来源',slotName:'source',width:110},
  {title:'负责人',slotName:'manager',width:150},{title:'城市',dataIndex:'cityName',width:100},
  {title:'门店电话',dataIndex:'contactPhone',width:140},{title:'地址',dataIndex:'address',width:260,ellipsis:true,tooltip:true},
  {title:'状态',slotName:'status',width:90},{title:'更新时间',dataIndex:'updateTime',width:170},
  {title:'操作',slotName:'actions',width:80,fixed:'right'}
];
const parentOptions=computed(()=>records.value.filter(x=>x.id!==editingId.value));
const rules=computed(()=>({
  sourceType:[{required:true,message:'请选择创建方式'}],
  hllShopId:form.sourceType==='HUALALA'?[{required:true,message:'请选择哗啦啦门店'}]:[],
  storeCode:[{required:true,message:'请输入门店编码'}],
  storeName:[{required:true,message:'请输入门店名称'}]
}));

onMounted(async()=>{await Promise.all([load(),loadManagers(),loadHll()])});
async function load(){
  loading.value=true;
  try{
    if(preview){records.value=previewRecords;total.value=2;return}
    const result=await fetchSystemStores(query);records.value=result.records;total.value=result.total;
  }catch(e){Message.error(errorText(e,'系统门店加载失败'))}finally{loading.value=false}
}
function search(){query.page=1;load()}
function reset(){query.keyword='';query.status=undefined;query.sourceType=undefined;query.page=1;load()}
function pageSizeChanged(size:number){query.pageSize=size;query.page=1;load()}
function resetForm(){editingId.value=undefined;Object.assign(form,emptyForm());formRef.value?.clearValidate()}
function openCreate(){resetForm();visible.value=true;loadHll();loadManagers()}
function openEdit(record:SystemStoreItem){
  resetForm();editingId.value=record.id;
  Object.assign(form,{parentId:record.parentId||undefined,storeCode:record.storeCode,storeName:record.storeName,
    sourceType:record.sourceType,hllShopId:record.hllShopId,managerUserId:record.managerUserId,
    cityName:record.cityName,address:record.address,contactPhone:record.contactPhone,
    status:record.status,sortOrder:record.sortOrder});
  visible.value=true;loadHll('',record.id);loadManagers();
}
function sourceChanged(){
  form.hllShopId=undefined;form.storeCode='';form.storeName='';
  form.cityName='';form.address='';form.contactPhone='';formRef.value?.clearValidate();
  if(form.sourceType==='HUALALA')loadHll();
}
function hllChanged(value:unknown){
  const selectedId=typeof value==='number'?value:Number(value);
  const item=hllOptions.value.find(x=>x.id===selectedId);if(!item)return;
  form.storeCode=item.externalShopId;form.storeName=item.shopName;
  form.cityName=item.cityName;form.address=item.address;form.contactPhone=item.phone;
}
function searchHll(value:string){if(hllTimer)clearTimeout(hllTimer);hllTimer=window.setTimeout(()=>loadHll(value,editingId.value),300)}
async function loadHll(keyword='',currentStoreId?:number){
  hllLoading.value=true;
  try{
    hllOptions.value=preview?[{id:70,externalShopId:'76927618',shopCode:'1100',shopName:'同庆楼合肥马鞍山路店',
      cityName:'合肥',address:'庐阳区',phone:'0551-12345678',imported:false}]
      :await fetchHllShopOptions(keyword,currentStoreId);
  }finally{hllLoading.value=false}
}
function searchManagers(value:string){if(managerTimer)clearTimeout(managerTimer);managerTimer=window.setTimeout(()=>loadManagers(value),300)}
async function loadManagers(keyword=''){
  managerLoading.value=true;
  try{managers.value=preview?[{id:1,name:'张店长',phone:'13800000000',employeeNumber:'A001'}]:await fetchStoreManagerOptions(keyword)}
  finally{managerLoading.value=false}
}
async function submit(){
  const result=await formRef.value?.validate();if(result)return;
  saving.value=true;
  try{
    if(!preview){if(editingId.value)await updateSystemStore(editingId.value,{...form});else await createSystemStore({...form})}
    Message.success(editingId.value?'系统门店已更新':'系统门店已创建');visible.value=false;await load();
  }catch(e){Message.error(errorText(e,'保存失败'))}finally{saving.value=false}
}
async function remove(record:SystemStoreItem){
  try{
    if(preview){records.value=records.value.filter(x=>x.id!==record.id);total.value=records.value.length}
    else{await deleteSystemStore(record.id);await load()}
    Message.success('系统门店已删除');
  }catch(e){Message.error(errorText(e,'删除失败'))}
}
function errorText(e:unknown,fallback:string){return e instanceof Error?e.message:fallback}
</script>

<style scoped>
.store-page{padding:20px;min-height:100%;background:var(--tql-bg-canvas)}.page-header{display:flex;justify-content:space-between;align-items:flex-start;margin-bottom:16px}
.page-header h2{margin:0 0 6px;font-size:22px;color:var(--tql-text-primary)}.page-header p{margin:0;color:var(--tql-text-tertiary)}.search-card{margin-bottom:16px}
.list-card{min-height:560px}.table-toolbar{display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;color:var(--tql-text-secondary)}
.store-cell,.manager-cell{display:flex;flex-direction:column;gap:4px}.store-cell span,.manager-cell small,.muted{color:var(--tql-text-tertiary)}
.pagination{display:flex;justify-content:flex-end;margin-top:16px}.source-tip{margin-bottom:18px}
</style>
