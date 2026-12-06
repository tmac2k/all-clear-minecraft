execute if entity @e[type=allclear:crew,nbt={CrewState:"captive"}] run tellraw @a {"text":"[ACTEST] PASS crew is captive in the pod"}
execute unless entity @e[type=allclear:crew,nbt={CrewState:"captive"}] run tellraw @a {"text":"[ACTEST] FAIL crew not captive"}
execute if entity @e[type=allclear:facsimile,nbt={FaceOpen:1b}] run tellraw @a {"text":"[ACTEST] PASS face open"}
execute if entity @e[type=allclear:blank] run tellraw @a {"text":"[ACTEST] PASS blank present"}
execute if entity @e[type=allclear:restless] run tellraw @a {"text":"[ACTEST] PASS restless present"}
execute at @p align xyz run setblock ~6 ~ ~8 minecraft:air destroy
allclear act 5
schedule function actest:check2 20t
