-- 幂等回滚 Redis 抢票资格与库存（仅当用户确实在已购集合中时才移除并加回 1 张库存，防重复回滚多加库存）
-- KEYS[1] : 票务剩余库存 Key
-- KEYS[2] : 已购用户集合 Key
-- ARGV[1] : 用户 userId

if redis.call('SISMEMBER', KEYS[2], ARGV[1]) == 1 then
    redis.call('SREM', KEYS[2], ARGV[1])
    if redis.call('EXISTS', KEYS[1]) == 1 then
        redis.call('INCR', KEYS[1])
    end
    return 1
end
return 0
