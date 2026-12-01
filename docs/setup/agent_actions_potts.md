---
title: Potts agent actions
nav_order: 2
parent: Agent actions
---

# Potts agent actions
{: .no_toc }

## Table of Contents
{: .no_toc .text-delta }

- TOC
{:toc}

The `action` tag defines a single action.
Nested tags include `action.parameter` for parameters and `action.register` for registration to a population.

```xml
<actions>
    <action id="[ID]" class="[CLASS]">
        <action.parameter id="[ID]" value="[VALUE]" scale="[SCALE]" />
        <action.register id="[ID]" />
        ...
    </action>
    ...
</actions>
```

{: .note }
An action with an unknown `class` is skipped without an error.

{% assign implementation = "potts" %}
{% include_relative actions/creation.md implementation=implementation %}
{% include_relative actions/parameter.md implementation=implementation %}
{% include_relative actions/register.md %}

## Recruit action (`recruit`)

Recruits cell agents of each registered population every tick from sites in a supply mask layer, which stands for the vasculature.
The sites are the voxels with a positive mask value m, each with rate `R_BASE` × m × dA, where dA is the voxel area.
The mask is read once, on the first step, and must have no operations.
Each site rate is multiplied by f = S / (`K_RECRUIT` + S) for the summed value S of the `SIGNALS` layers at the site (f = 1 if `SIGNALS` is `NONE`) and by the tick length.
The number recruited each tick is drawn from a Poisson distribution with the summed rate, and sites are chosen in proportion to their rates.
Each new cell starts on one random empty interior voxel within `D_RECRUIT` of its site and grows toward its critical volume; if there is none, the attempt fails.

| PARAMETER   | UNITS          | DEFAULT  | DESCRIPTION |
| ----------- | -------------- | -------- | ----------- |
| `R_BASE`    | cells/hour/mm² | 0        | recruitment rate at full supply (mask = 1) and saturating signal; 0 disables recruitment |
| `SIGNALS`   |                | `NONE`   | comma-separated ids of layers whose summed value drives recruitment, or `NONE` for a constant rate |
| `K_RECRUIT` | (layer units)  | 1        | half-saturation of the summed signal |
| `D_RECRUIT` | µm             | 10       | distance from a site that recruited cells are inserted within |
| `MASK`      |                | `SUPPLY` | id of the supply mask layer (0 = no supply, 1 = full supply) |

- New cells get the next unused ids and take their first step on the tick after recruitment.
- Populations that use regions cannot be recruited.

### Example: Recruiting macrophages driven by INF

_Population `MAC` uses the `macrophage` cell class. The action is registered to the population id, `MAC`._

```xml
<actions>
    <action id="RECRUIT_INF" class="recruit">
        <action.parameter id="R_BASE" value="1.0" />
        <action.parameter id="SIGNALS" value="INF" />
        <action.parameter id="K_RECRUIT" value="1" />
        <action.register id="MAC" />
    </action>
</actions>
```
