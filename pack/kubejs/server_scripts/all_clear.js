// All Clear: server scripts (recipes, events, Restless spawn logic).
// Reload in-game with /reload.

ServerEvents.loaded(event => {
  console.info('[All Clear] server scripts loaded')
})

// The Interdiction Pylon stops mob spawns over a whole area, which undoes the night (the reason Torchmaster was cut).
ServerEvents.recipes(event => {
  event.remove({ id: 'pylons:interdiction_pylon' })
})
