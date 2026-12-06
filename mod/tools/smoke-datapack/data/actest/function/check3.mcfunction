execute store result score #resc actest if entity @e[type=allclear:facsimile,nbt={Role:"rescuer"}]
execute store result score #carried actest if entity @e[type=allclear:crew,predicate=actest:riding]
tellraw @a [{"text":"[ACTEST] rescuers: "},{"score":{"name":"#resc","objective":"actest"}},{"text":", crew carried: "},{"score":{"name":"#carried","objective":"actest"}}]
allclear steward destroyed
tellraw @a {"text":"[ACTEST] STEWARD destroyed: Facsimiles should be slumped and dark"}
schedule function actest:check4 100t
