# Doomed Traits Additions

Аддон для Doomed (doomedmatu 0.4.7.x, Forge 1.20.1). Добавляет категорию «Doomed traits additions»
на экран выбора черт с недостатками:

| Черта | Очки | Эффект |
|---|---|---|
| Непереносимость лактозы | +1 | молочное (и торт) вызывает рвоту |
| Слабоумие | +3 | INT стартует с 6, опыт INT -25%, несовместимо с «Сообразительностью» |
| Социофобия | +2 | рядом (6 блоков) игроки/торговцы Doomed портят настроение, пока оно > -45 |
| Вегетарианство | +3 | мясо: рвота и -10 настроения; при RBC < 75%: -5 и шанс рвоты 20% |
| Анорексия | +4 | недовес (-30 кг), сила и стойкость стартуют с 8 |

## Сборка
1. Репозиторий должен быть **приватным** (лицензия Doomed - All Rights Reserved).
2. Положи jar Doomed в `libs/doomedmatu.jar` (нужен только для компиляции).
3. Залей в GitHub -> Actions -> Build -> Artifacts -> `doomed-traits-additions` -> jar в папку mods
   (на клиент и на сервер).

## Где крутить числа
- `server/AdditionalTraitEvents.java` - настроение, шансы, радиус и скорость социофобии
- `server/FoodClassifier.java` - что считается мясом/молочкой (`FISH_COUNTS_AS_MEAT`)
- `server/AnorexiaStart.java` - стартовый недовес
- `AddTraits.java` - сдвиги уровней и множитель опыта
- `AddTrait.java` - цены черт
- `assets/doomed_traits_additions/lang/` - тексты
