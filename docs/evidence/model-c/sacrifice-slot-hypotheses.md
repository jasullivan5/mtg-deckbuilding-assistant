# Sacrifice slot comparison design

Use the PR #122 28-card configuration as the reference. Keep eight Mountains, eight Swamps, four Goblin Bombardments, four Zulaport Cutthroats and the established red opponent. Substitute only the four Doomed Dissenter slots. The configured death response query provides the candidate evidence and a native control verifies each replacement. Record the verdict even if discovery cannot resolve the dynamic output.

- Doomed Dissenter and Carrier Thrall share the two-mana commitment and can each replenish one creature. The Thrall has higher printed power. Its Scion has lower power and toughness than the Zombie and also offers a sacrifice mana route. Expect a prepared native state in which this route enables a cast that needs one generic mana.
- Nested Shambler needs one black mana. It can restore a creature at ordinary printed power but arrives tapped. It retains a source-power condition and can create a different number if the source's power changes. Expect earlier access where black mana is present and a later blocking opportunity for the replacement. The comparison does not add power-changing support.
- Keep native choices under the expanded, unframed EXTENDED sampler used in PR #122. Expect no predetermined ordering of terminal outcomes. Preserve first access and affordable offer, paid casts, isolated token births, resolved linked drains, resource uses and boundaries individually.

Use a four-start pilot per arm at engine batch 290000. Use two 12-start batches at 291000 and 292000, reversing arm order for the second batch. Policy seeds add 10,000 to engine seeds. Independently initialize each deck and preserve each replay. Horizon is 24 player turns or 1,100 submissions.
