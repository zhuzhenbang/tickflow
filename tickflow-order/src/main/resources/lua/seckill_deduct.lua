-- 高并发抢票：Redis 原子预扣减库存 + 一人限购一单
-- KEYS[1] : 票务剩余库存 Key（String）
-- KEYS[2] : 已购用户集合 Key（Set）
-- ARGV[1] : 当前下单用户 userId
-- 返回码  : -1 未预热 | -2 重复抢购 | 0 已售罄 | 1 扣减成功
local ticketKey = KEYS[1]
local userKey = KEYS[2]
local userId = ARGV[1]

if redis.call('EXISTS', ticketKey) == 0 then
    return -1
end
if redis.call('SISMEMBER', userKey, userId) == 1 then
    return -2
end
local stock = tonumber(redis.call('GET', ticketKey))
if not stock or stock <= 0 then
    return 0
end
redis.call('DECR', ticketKey)
redis.call('SADD', userKey, userId)
return 1
