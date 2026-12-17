# Ambra DLC — исходники шести ротаций и Neuro v2

Выбор режимов находится в client/modules/combat/AttackAuraModule.java. Классы ниже лежат в client/modules/helper относительно src/main/java/wtf/wyvern.

| Режим | Поле | Реализация |
|---|---|---|
| Sloth1 | D | MathHelper6 |
| Sloth2 | E | MathHelper7 |
| Arty Grief | L | new VecHelper1(false) |
| Arty Grief Fast | M | new VecHelper1(true) |
| Space Time | J | VecHelper7 |
| SlimeWorld | G | Helper4 наследует Helper2 |

Это выборка оригинальных файлов. Для сборки нужны остальные части проекта Ambra и его зависимости.

## Neuro v2

Поле K вызывает MathHelper5, затем NeuroModel. Сеть из utility/neuro/GruBlock.java получает 16 тиков по 52 признака. Однослойная GRU на 96 единиц выдаёт состояние для каждого тика. Затем Linear 96 → 64, ReLU, Linear 64 → 5. При прогнозе выбирается последний тик. Для поворота используются первые два числа.

Записи находятся в neuro_v2_sessions, модель с префиксом neuro_v2 и neuro_v2.norm в ai_models относительно Wyvern.DIRECTORY. В исходном архиве нет сессий CSV и комплекта весов Neuro v2.

NeuroTrainer выбирает строки human, формирует окна с шагом 2, нормализует признаки по среднему и стандартному отклонению. Размер батча 32, скорость обучения 0.001, по умолчанию 10 эпох. NeuroLoss суммирует взвешенную MSE углов, 0.5 × BCE клика и 0.5 × MSE координат только на кликах.

Внимание. В NeuroPredictorImpl смещение массива объявлено как byte. После трёх прибавлений 52 оно станет −100. В NeuroTrainer также используются byte для индексов окон и батчей. При переносе стоит проверить эти места и заменить индексы на int. Здесь оригиналы сохранены без исправлений.

## CSV по порядку, нумерация с 1

Первые 52 поля — входы, 53–57 — цели обучения, 58 — отметка попадания, 59–62 — метаданные.
1. player_yaw
2. player_pitch
3. player_dyaw
4. player_dpitch
5. player_on_ground
6. player_sprinting
7. player_move_forward
8. player_move_strafe
9. player_vel_right
10. player_vel_forward
11. player_vel_y
12. player_hurt_time
13. player_air_ticks
14. player_pose
15. player_held_sword
16. player_held_axe
17. player_held_mace
18. player_held_trident
19. player_fall_distance
20. player_mace_smash_ready
21. player_blocking
22. player_using_item
23. target_dist_hitbox
24. target_rel_right
25. target_rel_up
26. target_rel_forward
27. target_vel_right
28. target_vel_up
29. target_vel_forward
30. target_bbox_height
31. target_bbox_width
32. target_on_ground
33. target_air_ticks
34. target_hurt_time
35. target_shielded
36. target_los
37. aim_err_yaw_center
38. aim_err_pitch_center
39. aim_err_yaw_edge
40. aim_err_pitch_edge
41. aim_uv_x
42. aim_uv_y
43. aim_ray_hit
44. target_ang_vel_yaw
45. target_ang_vel_pitch
46. aim_ray_miss_dist
47. timing_ticks_since_attack
48. timing_attack_cooldown
49. timing_ticks_since_target
50. timing_recent_clicks
51. timing_crit_ready
52. timing_last_swing_hit
53. dyaw_next
54. dpitch_next
55. click
56. click_uv_x
57. click_uv_y
58. swing_hit
59. tick
60. segment_id
61. target_id
62. source
