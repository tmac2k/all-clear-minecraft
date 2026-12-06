scoreboard players set #started actest 1
tellraw @a {"text":"[ACTEST] player joined, setting up in 5 s"}
schedule function actest:setup 100t
