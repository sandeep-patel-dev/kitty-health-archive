# 本机 MCP
Hub → 添加服务器 → Streamable HTTP → http://127.0.0.1:18765/mcp 。配置 Authorization 请求头，值为 Bearer 加空格和手机生成的令牌。每次换令牌需重新配对。仅允许原生客户端，无 Origin。POST 定长 JSON，上限 32 KiB。协议 2025-06-18，无会话、无 SSE。
默认仅 health_list / health_stats，支持 type、from、to（含首尾，按事件起始日）、q。list 默认 10 条，limit 1–20，offset 从 0 开始。写入开启后重新发现工具并逐项授权。
health_add 传 key、type、time、zone、source、data，可带 note。time 为 UTC Instant，zone 为 IANA。key 每次操作新建，重试沿用同一键和原请求，8–80 位英文数字、短横线或下划线。
health_update 需要 id、version、key、time、zone、source、data、note，整条替换，先查最新版本。health_end 传 id、version、key、end 日期。health_delete 传 id、version、key，恢复仅手机可操作。
data 所有值用字符串，未知省略。字段见 tools/list 与 Book.FIELDS。来源 self、doctor、exam、device、ai。转述保留原始来源，AI 推论不得冒充诊断。每次调用检查 isError；冲突先重新查询。
