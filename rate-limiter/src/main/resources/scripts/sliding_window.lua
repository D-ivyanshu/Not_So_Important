-- KEYS[1] = key            e.g. "RL:SW:<ip>"
-- ARGV[1] = now (ms)
-- ARGV[2] = window (ms)    e.g. 60000
-- ARGV[3] = limit          e.g. 10
-- ARGV[4] = member         a unique id for this request
-- Returns: 0 if allowed, otherwise retry-after in ms

local key    = KEYS[1]
local now    = tonumber(ARGV[1])
local window = tonumber(ARGV[2])
local limit  = tonumber(ARGV[3])
local member = ARGV[4]

-- TODO 1: remove every entry with a score from 0 to (now - window)
redis.call('ZREMRANGEBYSCORE', key, 0, now - window);
-- TODO 2: count the remaining entries
local count = redis.call('ZCARD', key);
-- TODO 3: if count < limit:
--           add this request (score = now, member = member)
--           set PEXPIRE on the key to window (why? think about inactive users)
--           return 0
if count < limit then
    redis.call('ZADD', key, now, member)
    redis.call('PEXPIRE', key, window)
    return 0
else
    local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES');
    local oldestScore = tonumber(oldest[2])
    return (oldestScore + window) - now
end
-- TODO 4: otherwise:
--           get the oldest entry: redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
--             → returns {member, score}, so the score is at index [2]
--           retry = (oldest score + window) - now
--           return retry