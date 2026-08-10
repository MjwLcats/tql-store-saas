UPDATE sys_store s
JOIN integration_hll_shop h
  ON h.tenant_id=s.tenant_id
 AND h.id=s.hll_shop_id
   SET s.store_code=h.external_shop_id
 WHERE s.source_type='HUALALA'
   AND h.external_shop_id IS NOT NULL
   AND h.external_shop_id<>''
   AND s.store_code<>h.external_shop_id;
