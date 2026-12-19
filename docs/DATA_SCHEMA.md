计划采用版本化加密存储，旧版本逐级迁移，未知版本拒绝写入，禁止清库。

v1 使用单进程同步写事务。events 追加 UUID、type、time（UTC Instant）、zone（IANA）、created、modified、writer、source、data、note、version、deleted。删除保留历史。keys 用写入者与幂等键的摘要索引请求摘要和回执。audit 保留最近 300 条。按事件所在时区计算日期，缺字段表示未知，durationDays 包含首尾，cycleDays 为相邻起始日间隔。
