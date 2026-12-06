gamemode creative @a
time set day
weather clear
kill @e[type=#actest:allclear_mobs]
allclear act 3
allclear steward online
execute at @p align xyz run fill ~-8 ~-1 ~2 ~8 ~-1 ~14 minecraft:stone
execute at @p align xyz run fill ~-8 ~ ~2 ~8 ~4 ~14 minecraft:air
execute at @p align xyz run summon allclear:restless ~-4 ~ ~8
execute at @p align xyz run summon allclear:facsimile ~-2 ~ ~6 {Tags:["actest_settler"]}
execute at @p align xyz run summon allclear:facsimile ~0 ~ ~10 {Variant:"android",Role:"sentry",Tags:["actest_sentry"]}
execute at @p align xyz run summon allclear:facsimile ~2 ~ ~6 {Tags:["actest_face"]}
execute at @p align xyz run setblock ~6 ~ ~8 allclear:crew_pod[half=lower,facing=north]
execute at @p align xyz run setblock ~6 ~1 ~8 allclear:crew_pod[half=upper,facing=north]
execute at @p align xyz run summon allclear:crew ~6.5 ~0.125 ~8.5 {CrewState:"captive",Variant:2,Tags:["actest_crew"]}
execute at @p align xyz run summon allclear:blank ~-6 ~ ~6 {Forming:1b}
allclear facsimile face open @e[tag=actest_face]
tellraw @a {"text":"[ACTEST] spawned test mobs"}
schedule function actest:check1 60t
