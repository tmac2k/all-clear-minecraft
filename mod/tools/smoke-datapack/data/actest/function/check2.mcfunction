execute if entity @e[type=allclear:crew,nbt={CrewState:"captive"}] run tellraw @a {"text":"[ACTEST] FAIL crew still captive after the pod broke"}
execute unless entity @e[type=allclear:crew,nbt={CrewState:"captive"}] if entity @e[type=allclear:crew] run tellraw @a {"text":"[ACTEST] PASS crew freed when the pod broke"}
execute if entity @e[tag=actest_settler,nbt={Role:"squad"}] run tellraw @a {"text":"[ACTEST] PASS settler joined the squad at act 5"}
execute unless entity @e[tag=actest_settler,nbt={Role:"squad"}] run tellraw @a {"text":"[ACTEST] FAIL settler did not join the squad at act 5"}
allclear act 3
execute as @p at @s run allclear scene carry 2
schedule function actest:check3 20t
