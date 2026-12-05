#!/usr/bin/env python3
"""Generates assets/wheelislands/lang/en_us.json and ru_ru.json from a single table and checks key coverage."""
import json, os, re, sys

ROOT = os.path.join(os.path.dirname(__file__), '..')
OUT = os.path.join(ROOT, 'src/main/resources/assets/wheelislands/lang')
NS = 'wheelislands'
T = {}  # key -> (en, ru)


def add(key, en, ru):
    T[key] = (en, ru)


# ---------------------------------------------------------------- blocks / items / entities
for k, en, ru in [
    ('bronze_block', 'Bronze Block', 'Бронзовый блок'),
    ('kingdom_core', 'Royal Castle Core', 'Сердце королевского замка'),
    ('control_point', 'Control Point', 'Контрольная точка'),
    ('wheel_core', 'Wheel Hub', 'Ступица Колеса'),
    ('wheel_console', 'Wheel Console', 'Пульт Колеса'),
    ('wheel_lamp', 'Sector Lamp', 'Лампа сектора'),
    ('cogwheel', 'Cogwheel', 'Шестерня'),
    ('windmill_generator', 'Windmill Generator', 'Ветряной генератор'),
    ('town_hall', 'Town Hall', 'Ратуша'),
    ('barracks', 'Barracks', 'Казармы'),
    ('arsenal', 'Arsenal', 'Арсенал'),
    ('warehouse', 'State Warehouse', 'Государственный склад'),
    ('house', 'House', 'Жилой дом'),
    ('sawmill', 'Sawmill', 'Лесопилка'),
    ('foundry', 'Foundry', 'Металлургический завод'),
    ('mechanical_farm', 'Mechanical Farm', 'Механическая ферма'),
    ('port', 'Port', 'Порт'),
    ('signal_tower', 'Signal Tower', 'Сигнальная башня'),
    ('watchtower', 'Watchtower', 'Сторожевая башня'),
    ('fortress_wall', 'Fortress Wall', 'Крепостная стена'),
    ('fortress_gate', 'Fortress Gate', 'Крепостные ворота'),
    ('cannon', 'Coastal Cannon', 'Береговая пушка'),
]:
    add('block.%s.%s' % (NS, k), en, ru)
for k, en, ru in [
    ('royal_charter', 'Royal Charter', 'Королевская грамота'),
    ('command_staff', "Marshal's Staff", 'Жезл маршала'),
    ('spear', 'Spear', 'Копьё'),
    ('bronze_sword', 'Bronze Sword', 'Бронзовый меч'),
    ('cannonball', 'Cannonball', 'Пушечное ядро'),
    ('scout_ship', 'Scout Ship', 'Разведывательный корабль'),
    ('transport_ship', 'Transport Ship', 'Транспортный корабль'),
    ('trade_ship', 'Trade Ship', 'Торговый корабль'),
    ('war_ship', 'War Ship', 'Военный корабль'),
    ('gear_icon', 'Gear', 'Шестерёнка'),
    ('wheel_icon', 'Wheel Emblem', 'Эмблема Колеса'),
]:
    add('item.%s.%s' % (NS, k), en, ru)
add('entity.%s.soldier' % NS, 'Soldier', 'Солдат')
add('entity.%s.ship' % NS, 'Ship', 'Корабль')
add('itemGroup.%s.main' % NS, 'Create: Wheel Islands', 'Create: Wheel Islands')
add('generator.%s.wheel_islands' % NS, 'Create: Wheel Islands', 'Create: Wheel Islands (Архипелаг)')
add('key.%s.open' % NS, 'Open Kingdom Interface', 'Открыть интерфейс королевства')
add('key.categories.%s' % NS, 'Wheel Islands', 'Wheel Islands')
add('subtitles.%s.generic' % NS, 'Wheel Islands', 'Wheel Islands')

# ---------------------------------------------------------------- enums
for i, (en, ru) in enumerate([('King', 'Король'), ('General', 'Генерал'), ('Treasurer', 'Казначей'), ('Builder', 'Строитель'), ('Citizen', 'Гражданин')]):
    add('role.%s.%s' % (NS, ['king', 'general', 'treasurer', 'builder', 'citizen'][i]), en, ru)
for k, en, ru in [('neutral', 'Neutral', 'Нейтралитет'), ('alliance', 'Alliance', 'Союз'), ('trade', 'Trade agreement', 'Торговое соглашение'),
                  ('non_aggression', 'Non-aggression pact', 'Договор о ненападении'), ('war', 'WAR', 'ВОЙНА')]:
    add('rel.%s.%s' % (NS, k), en, ru)
for k, en, ru in [('gold', 'Gold', 'Золото'), ('iron', 'Iron', 'Железо'), ('wood', 'Wood', 'Дерево'), ('stone', 'Stone', 'Камень'),
                  ('food', 'Food', 'Еда'), ('coal', 'Coal', 'Уголь'), ('copper', 'Copper', 'Медь')]:
    add('res.%s.%s' % (NS, k), en, ru)
units = [
    ('swordsman', 'Swordsman', 'Мечник', 'Reliable shield infantry.', 'Надёжная пехота со щитом.'),
    ('archer', 'Archer', 'Лучник', 'Ranged damage dealer, fragile in melee.', 'Стреляет издалека, слаб в ближнем бою.'),
    ('spearman', 'Spearman', 'Копейщик', 'Sturdy line holder with a bronze spear.', 'Стойкий боец с бронзовым копьём.'),
    ('heavy', 'Heavy Infantry', 'Тяжёлая пехота', 'Slow and heavily armoured.', 'Медлительная, но очень прочная.'),
    ('knight', 'Knight', 'Рыцарь', 'Fast elite fighter. Needs an Arsenal.', 'Быстрый элитный воин. Нужен Арсенал.'),
    ('scout', 'Scout', 'Разведчик', 'Very fast; reveals enemy troops on the map.', 'Очень быстрый; показывает врагов на карте.'),
    ('engineer', 'Engineer', 'Инженер', 'Repairs fortifications inside your territory.', 'Чинит укрепления на вашей территории.'),
    ('siege', 'Siege Unit', 'Осадное подразделение', 'Launches explosive shots at enemies. Needs an Arsenal.', 'Стреляет взрывными снарядами. Нужен Арсенал.'),
]
for k, en, ru, den, dru in units:
    add('unit.%s.%s' % (NS, k), en, ru)
    add('unit.%s.%s.desc' % (NS, k), den, dru)
for k, en, ru in [('town_hall', 'Town Hall', 'Ратуша'), ('barracks', 'Barracks', 'Казармы'), ('arsenal', 'Arsenal', 'Арсенал'),
                  ('warehouse', 'Warehouse', 'Склад'), ('house', 'House', 'Жилой дом'), ('sawmill', 'Sawmill', 'Лесопилка'),
                  ('foundry', 'Foundry', 'Металлургический завод'), ('farm', 'Mechanical Farm', 'Механическая ферма'), ('port', 'Port', 'Порт'),
                  ('signal', 'Signal Tower', 'Сигнальная башня'), ('tower', 'Watchtower', 'Сторожевая башня'), ('wall', 'Fortress Wall', 'Крепостная стена'),
                  ('gate', 'Fortress Gate', 'Крепостные ворота')]:
    add('building.%s.%s' % (NS, k), en, ru)
for k, en, ru in [('scout', 'Scout Ship', 'Разведывательный корабль'), ('transport', 'Transport Ship', 'Транспортный корабль'),
                  ('trade', 'Trade Ship', 'Торговый корабль'), ('war', 'War Ship', 'Военный корабль')]:
    add('ship.%s.%s' % (NS, k), en, ru)
for k, en, ru in [('follow', 'Follow', 'Следовать'), ('guard', 'Guard', 'Защищать'), ('patrol', 'Patrol', 'Патрулировать'), ('escort', 'Escort', 'Сопровождать'),
                  ('move', 'Move', 'Переместиться'), ('attack', 'Attack', 'Атаковать'), ('retreat', 'Retreat', 'Отступить'), ('return', 'To barracks', 'В казармы')]:
    add('cmd.%s.%s' % (NS, k), en, ru)
for i, (en, ru) in enumerate([('Recruit', 'Рекрут'), ('Footman', 'Пехотинец'), ('Sergeant', 'Сержант'), ('Captain', 'Капитан'), ('Knight', 'Рыцарь'), ('Commander', 'Командир'), ('Marshal', 'Маршал')]):
    add('rank.%s.%d' % (NS, i), en, ru)
for k, en, ru in [('alliance', 'Alliance', 'Союз'), ('trade', 'Trade Agreement', 'Торговое соглашение'), ('non_aggression', 'Non-Aggression Pact', 'Договор о ненападении'), ('peace', 'Peace Treaty', 'Мирное соглашение')]:
    add('treaty.%s.%s' % (NS, k), en, ru)
for k, en, ru in [('center', 'Central Island', 'Центральный остров'), ('snow', 'Snow Island', 'Снежный остров'), ('jungle', 'Jungle Island', 'Джунглевый остров'),
                  ('desert', 'Desert Island', 'Пустынный остров'), ('mushroom', 'Mushroom Island', 'Грибной остров'), ('forest', 'Forest Island', 'Лесной остров'),
                  ('mountain', 'Mountain Island', 'Горный остров')]:
    add('island.%s.%s' % (NS, k), en, ru)

# ---------------------------------------------------------------- wheel events (name, desc, condition)
events = [
    ('great_trade', 'Great Trade', 'Великая торговля', 'Trade routes pay double and taxes rise by a quarter for every kingdom.', 'Торговые пути приносят вдвое больше, налоги всех королевств растут на четверть.', 'At least two kingdoms exist.', 'Существуют минимум два королевства.'),
    ('rich_harvest', 'Rich Harvest', 'Богатый урожай', 'Food production is doubled.', 'Производство еды удвоено.', 'Always possible.', 'Всегда возможно.'),
    ('strong_storm', 'Strong Storm', 'Сильный шторм', 'A thunderstorm covers the archipelago. Sailing is dangerous.', 'Над архипелагом бушует гроза. Плавание опасно.', 'Always possible.', 'Всегда возможно.'),
    ('drought', 'Drought', 'Засуха', 'The sky clears and food production is halved.', 'Небо проясняется, производство еды вдвое меньше.', 'Always possible.', 'Всегда возможно.'),
    ('iron_age', 'Iron Age', 'Железная эпоха', 'Iron and copper production x2, units train faster and cost less, players gain Strength.', 'Железо и медь x2, войска готовятся быстрее и стоят дешевле, игроки получают Силу.', 'Always possible.', 'Всегда возможно.'),
    ('sea_expedition', 'Sea Expedition', 'Морская экспедиция', 'Players gain Dolphin\'s Grace for fast swimming - a perfect time to sail.', 'Игроки получают Грацию дельфина - лучшее время для плаваний.', 'Always possible.', 'Всегда возможно.'),
    ('festival', 'Festival', 'Праздник', 'Population grows twice as fast, players regenerate, fireworks over the plaza.', 'Население растёт вдвое быстрее, игроки восстанавливают здоровье, над площадью - салют.', 'Always possible.', 'Всегда возможно.'),
    ('recovery', 'Time of Recovery', 'Время восстановления', 'Units and players heal, territory capture is twice as slow.', 'Войска и игроки лечатся, захват территорий вдвое медленнее.', 'A war is running or a territory is under attack.', 'Идёт война или территория атакована.'),
    ('golden_age', 'Golden Age', 'Золотой век', 'Taxes x1.5, gold production x2, players gain Luck.', 'Налоги x1.5, добыча золота x2, игроки получают Удачу.', 'A kingdom owns at least three territories.', 'У какого-либо королевства минимум три территории.'),
    ('great_construction', 'Great Construction', 'Великое строительство', 'Claiming and upgrading territories costs half, players mine faster.', 'Присоединение и улучшение территорий вдвое дешевле, игроки копают быстрее.', 'Always possible.', 'Всегда возможно.'),
    ('economic_crisis', 'Economic Crisis', 'Экономический кризис', 'Taxes are halved and army upkeep rises by half.', 'Налоги вдвое меньше, содержание армии дороже на половину.', 'At least two kingdoms exist.', 'Существуют минимум два королевства.'),
    ('unusual_weather', 'Unusual Weather', 'Необычная погода', 'Rain and sun alternate every minute; players fall slowly.', 'Дождь и солнце сменяются каждую минуту; игроки медленно падают.', 'Always possible.', 'Всегда возможно.'),
    ('exploration', 'Age of Exploration', 'Период исследований', 'Players move faster - visit island landmarks and ruins.', 'Игроки быстрее передвигаются - пора исследовать достопримечательности островов.', 'Always possible.', 'Всегда возможно.'),
    ('abundance', 'Resource Abundance', 'Ресурсное изобилие', 'All resource production is doubled.', 'Вся добыча ресурсов удвоена.', 'Always possible.', 'Всегда возможно.'),
    ('sea_event', 'Sea Event', 'Морское событие', 'Treasure barrels drift near the islands; their coordinates are announced in chat.', 'У островов плавают бочки с сокровищами; координаты объявляются в чате.', 'Always possible.', 'Всегда возможно.'),
    ('special', 'Special World Event', 'Особое мировое событие', 'Call of the Ancients: every kingdom receives 5 swordsmen, 3 archers and +50 of each resource.', 'Зов предков: каждое королевство получает 5 мечников, 3 лучников и +50 каждого ресурса.', 'The wheel has been spun at least twice.', 'Колесо уже вращалось минимум дважды.'),
]
for k, en, ru, d_en, d_ru, c_en, c_ru in events:
    add('event.%s.%s' % (NS, k), en, ru)
    add('event.%s.%s.desc' % (NS, k), d_en, d_ru)
    add('event.%s.%s.cond' % (NS, k), c_en, c_ru)

# ---------------------------------------------------------------- building descriptions
builds = [
    ('town_hall', 'Administrative centre: +20 housing, opens the kingdom interface.', 'Административный центр: +20 жилья, открывает интерфейс королевства.'),
    ('barracks', 'Required to hire units; more barracks = faster training and +10 army size.', 'Нужны для найма; больше казарм - быстрее подготовка и +10 к размеру армии.'),
    ('arsenal', 'Unlocks Knights and Siege units.', 'Открывает рыцарей и осадные подразделения.'),
    ('warehouse', 'Right-click with items to deposit them. +4000 storage.', 'ПКМ с предметами - сдать в казну. +4000 к вместимости.'),
    ('house', '+10 housing for the population of its territory.', '+10 жилья для населения территории.'),
    ('sawmill', 'Wood production. Powered by a cogwheel network: x2, unpowered: x0.5.', 'Производство дерева. С питанием от шестерён x2, без питания x0.5.'),
    ('foundry', 'Burns coal to produce iron, copper and gold. Needs power for full output.', 'Сжигает уголь и даёт железо, медь и золото. Для полной отдачи нужна энергия.'),
    ('mechanical_farm', 'Automatic food production. Powered: x2.', 'Автоматическое производство еды. С питанием x2.'),
    ('port', 'Enables trade routes; trade ships unload cargo here.', 'Открывает торговые маршруты; сюда разгружаются торговые корабли.'),
    ('signal_tower', 'Extends the army command range across your network of towers.', 'Расширяет дальность командования армией по сети башен.'),
    ('watchtower', 'Adds fortress strength (slower enemy capture).', 'Добавляет прочность крепости (враг захватывает медленнее).'),
    ('fortress_wall', 'Six blocks of wall add one point of fortress strength.', 'Каждые шесть блоков стены добавляют единицу прочности крепости.'),
    ('fortress_gate', 'Only your kingdom and allies can open it.', 'Открывается только вашим королевством и союзниками.'),
    ('windmill_generator', 'Power source for the mechanical network. Needs open sky above.', 'Источник энергии механической сети. Нужно открытое небо над блоком.'),
    ('cogwheel', 'Transmits power between adjacent blocks (up to 48 blocks).', 'Передаёт энергию между соседними блоками (до 48 блоков).'),
]
for k, en, ru in builds:
    add('build.%s.%s' % (NS, k), en, ru)

# ---------------------------------------------------------------- log (history)
logs = [
    ('kingdom_founded', 'The kingdom %1$s was founded by %2$s (capital %3$s).', 'Основано королевство %1$s (основатель %2$s, столица %3$s).'),
    ('member_joined', '%1$s joined %2$s.', '%1$s вступил в %2$s.'),
    ('member_left', '%1$s left %2$s.', '%1$s покинул %2$s.'),
    ('member_kicked', '%1$s was expelled from %2$s.', '%1$s исключён из %2$s.'),
    ('role_changed', '%1$s is now %2$s.', '%1$s теперь %2$s.'),
    ('crown_transferred', '%1$s handed the crown to %2$s.', '%1$s передал корону игроку %2$s.'),
    ('kingdom_disbanded', 'The kingdom %1$s was disbanded.', 'Королевство %1$s распущено.'),
    ('proposal', '%1$s proposes to %2$s: %3$s.', '%1$s предлагает %2$s: %3$s.'),
    ('proposal_rejected', '%1$s rejected the proposal of %2$s.', '%1$s отклонил предложение %2$s.'),
    ('treaty_signed', '%1$s and %2$s signed: %3$s.', '%1$s и %2$s подписали: %3$s.'),
    ('war_declared', '%1$s declared war on %2$s!', '%1$s объявил войну %2$s!'),
    ('relations_broken', '%1$s broke relations with %2$s (%3$s).', '%1$s разорвал отношения с %2$s (%3$s).'),
    ('treaty_expired', 'The treaty between %1$s and %2$s expired (%3$s).', 'Договор между %1$s и %2$s истёк (%3$s).'),
    ('territory_gifted', '%1$s transferred %3$s to %2$s.', '%1$s передал территорию %3$s королевству %2$s.'),
    ('territory_claimed', '%1$s annexed %2$s.', '%1$s присоединил территорию %2$s.'),
    ('territory_upgraded', '%1$s reached level %2$s.', 'Территория %1$s достигла уровня %2$s.'),
    ('territory_captured', '%1$s captured %3$s from %2$s.', '%1$s захватил территорию %3$s у %2$s.'),
    ('capital_captured', '%1$s captured the CAPITAL %3$s of %2$s!', '%1$s захватил СТОЛИЦУ %3$s королевства %2$s!'),
    ('kingdom_fallen', '%1$s has lost all territories.', '%1$s потерял все территории.'),
    ('route_created', 'Trade route %1$s - %2$s established.', 'Открыт торговый маршрут %1$s - %2$s.'),
    ('trade_delivery', '%1$s delivered cargo to %2$s: value %3$s, paid %4$s gold.', '%1$s доставил груз в %2$s: стоимость %3$s, оплачено %4$s золота.'),
    ('desertion', '%1$s: %2$s soldiers deserted (unpaid upkeep).', '%1$s: дезертировало %2$s солдат (не оплачено содержание).'),
    ('wheel_started', '%1$s started the Wheel (%2$s).', '%2$s запустил Колесо (%1$s).'),
    ('wheel_event', 'The Wheel chose: %1$s (started by %2$s).', 'Колесо выбрало: %1$s (запустил %2$s).'),
    ('event_ended', 'Event ended: %1$s.', 'Событие закончилось: %1$s.'),
]
for k, en, ru in logs:
    add('log.%s.%s' % (NS, k), en, ru)

# ---------------------------------------------------------------- chat messages
msgs = [
    ('under_attack', 'ALARM! %1$s is being captured by %2$s!', 'ТРЕВОГА! %1$s захватывает %2$s!'),
    ('capital_captured', '%1$s captured the capital %3$s of %2$s!', '%1$s захватил столицу %3$s королевства %2$s!'),
    ('territory_captured', 'Your army captured %1$s!', 'Ваша армия захватила %1$s!'),
    ('territory_lost', '%1$s was captured by %2$s!', '%1$s захвачена королевством %2$s!'),
    ('kingdom_fallen', '%1$s has fallen - no territories remain.', '%1$s пало - не осталось территорий.'),
    ('building_registered', '%1$s registered in your territory.', '%1$s зарегистрирован на вашей территории.'),
    ('deposited', 'Deposited %1$s x %2$s into the treasury.', 'В казну сдано: %1$s x %2$s.'),
    ('powered', 'Powered by the mechanical network.', 'Питание от механической сети есть.'),
    ('unpowered', 'No power: connect a Windmill Generator with cogwheels.', 'Нет питания: подключите ветряной генератор шестернями.'),
    ('building_info', '%1$s', '%1$s'),
    ('cannon_loaded', 'Cannon loaded: %1$s / %2$s cannonballs.', 'Пушка заряжена: %1$s / %2$s ядер.'),
    ('cannon_full', 'The cannon is full (%1$s cannonballs).', 'Пушка заряжена полностью (%1$s ядер).'),
    ('cannon_info', 'Cannon: %1$s / %2$s ammo, range %3$s blocks, ~%4$s damage. Needs an Arsenal, fires only at enemies you are at war with.', 'Пушка: %1$s / %2$s ядер, дальность %3$s блоков, ~%4$s урона. Нужен Арсенал, стреляет только по врагам, с которыми идёт война.'),
    ('cannon_unclaimed', 'This cannon stands on neutral land and will not fire. Place it inside your territory.', 'Пушка стоит на нейтральной земле и стрелять не будет. Поставьте её на своей территории.'),
    ('port_blockaded', 'Your delivery to %1$s was blocked: the harbour is under naval blockade!', 'Доставка в %1$s сорвана: порт в морской блокаде!'),
    ('kingdom_founded', 'The kingdom %1$s was founded by %2$s!', 'Основано королевство %1$s! Основатель: %2$s.'),
    ('invite_click', '[Accept]', '[Принять]'),
    ('invited', '%2$s invites you to join %1$s.', '%2$s приглашает вас в королевство %1$s.'),
    ('invite_sent', 'Invitation sent to %1$s.', 'Приглашение отправлено игроку %1$s.'),
    ('member_joined', '%1$s joined the kingdom.', '%1$s вступил в королевство.'),
    ('member_left', '%1$s left the kingdom.', '%1$s покинул королевство.'),
    ('member_kicked', '%1$s was expelled.', '%1$s исключён.'),
    ('you_were_kicked', 'You were expelled from %1$s.', 'Вас исключили из королевства %1$s.'),
    ('role_changed', '%1$s is now %2$s.', '%1$s теперь %2$s.'),
    ('crown_transferred', '%1$s is the new king!', '%1$s - новый король!'),
    ('kingdom_disbanded', 'The kingdom %1$s was disbanded.', 'Королевство %1$s распущено.'),
    ('territory_claimed', 'Territory %1$s annexed by %2$s.', 'Территория %1$s присоединена (%2$s).'),
    ('trade_delivered', 'Cargo delivered to %1$s: value %2$s, you received %3$s gold.', 'Груз доставлен в %1$s: стоимость %2$s, получено золота: %3$s.'),
    ('trade_received', 'Cargo from %1$s received (value %2$s).', 'Получен груз от %1$s (стоимость %2$s).'),
    ('proposal_received', '%1$s proposes: %2$s.', '%1$s предлагает: %2$s.'),
    ('proposal_rejected', '%1$s rejected your proposal.', '%1$s отклонил ваше предложение.'),
    ('treaty_signed', '%1$s and %2$s signed: %3$s.', '%1$s и %2$s подписали: %3$s.'),
    ('war_declared', '%1$s declared WAR on %2$s!', '%1$s объявил ВОЙНУ королевству %2$s!'),
    ('relations_broken', '%1$s broke relations with %2$s.', '%1$s разорвал отношения с %2$s.'),
    ('territory_gifted', '%1$s transferred %3$s to %2$s.', '%1$s передал %3$s королевству %2$s.'),
    ('starving', 'Famine! Population shrinks and the army is unpaid.', 'Голод! Население сокращается, армия без содержания.'),
    ('desertion', '%1$s soldiers deserted.', 'Дезертировало солдат: %1$s.'),
    ('wheel_started', '%1$s of %2$s started the Wheel of Events!', '%1$s (%2$s) запустил Колесо событий!'),
    ('event_started', 'WORLD EVENT: %1$s - %2$s', 'МИРОВОЕ СОБЫТИЕ: %1$s - %2$s'),
    ('event_ended', 'Event ended: %1$s', 'Событие закончилось: %1$s'),
    ('sea_cargo', 'Floating cargo spotted near X %1$s, Z %2$s!', 'В море замечен груз: X %1$s, Z %2$s!'),
    ('points', '+%1$s war points (%2$s)', '+%1$s очков войны (%2$s)'),
    ('rank_up', '%1$s was promoted to %2$s!', '%1$s получает звание: %2$s!'),
    ('control_neutral', 'Neutral control point.', 'Нейтральная контрольная точка.'),
    ('control_info', '%1$s - owner: %2$s - capture: %3$s percent', '%1$s - владелец: %2$s - захват: %3$s процентов'),
    ('generator_ok', 'The generator is turning.', 'Генератор вращается.'),
    ('generator_blocked', 'The generator needs open sky above it.', 'Генератору нужно открытое небо над ним.'),
    ('staff_no_target', 'No target in range.', 'Цель вне досягаемости.'),
    ('units_ordered', '%1$s units ordered.', 'Приказ получили: %1$s.'),
    ('welcome_back', 'Welcome back to %1$s. Press K for the kingdom interface.', 'С возвращением в %1$s. Нажмите K - интерфейс королевства.'),
    ('welcome', 'Welcome to the archipelago! Press K (or craft a Royal Charter) to found your kingdom.', 'Добро пожаловать в архипелаг! Нажмите K (или создайте Королевскую грамоту), чтобы основать королевство.'),
    ('has_invites', 'You have pending kingdom invitations (press K).', 'У вас есть приглашения в королевства (нажмите K).'),
]
for k, en, ru in msgs:
    add('msg.%s.%s' % (NS, k), en, ru)
add('title.%s.war' % NS, 'WAR!', 'ВОЙНА!')
add('title.%s.war_sub' % NS, '%1$s vs %2$s', '%1$s против %2$s')

errs = [
    ('already_member', 'You already belong to a kingdom.', 'Вы уже состоите в королевстве.'),
    ('already_proposed', 'Proposal already sent.', 'Предложение уже отправлено.'),
    ('already_yours', 'This territory is already yours.', 'Эта территория уже ваша.'),
    ('army_cap', 'Army size limit reached (build barracks, grow the population).', 'Достигнут предел армии (стройте казармы, увеличивайте население).'),
    ('bad_relation', 'Not possible in the current relation.', 'Невозможно при текущих отношениях.'),
    ('bad_target', 'Invalid target.', 'Недопустимая цель.'),
    ('break_first', 'Break the alliance / pact first.', 'Сначала разорвите союз или договор.'),
    ('build_outside', 'Buildings must be placed in your own territory.', 'Постройки ставятся только на своей территории.'),
    ('deposit_here', 'Stand inside your own territory to deposit.', 'Для сдачи ресурсов нужно быть на своей территории.'),
    ('disabled', 'This system is disabled in the config.', 'Эта система отключена в настройках.'),
    ('gate_locked', 'The gate is locked.', 'Ворота заперты.'),
    ('invite_expired', 'The invitation expired.', 'Приглашение истекло.'),
    ('is_capital', 'The capital cannot be transferred or released.', 'Столицу нельзя передать или отказаться от неё.'),
    ('king_transfer_first', 'Transfer the crown first.', 'Сначала передайте корону.'),
    ('live_cap', 'Too many units deployed on the server.', 'На сервере слишком много развёрнутых юнитов.'),
    ('max_kingdoms', 'The maximum number of kingdoms is reached.', 'Достигнуто максимальное число королевств.'),
    ('max_level', 'Maximum level reached.', 'Достигнут максимальный уровень.'),
    ('max_players', 'The maximum number of players is reached.', 'Достигнуто максимальное число игроков.'),
    ('max_territories', 'Territory limit reached.', 'Достигнут предел числа территорий.'),
    ('name_short', 'The name is too short.', 'Название слишком короткое.'),
    ('name_taken', 'This name is taken.', 'Это название уже занято.'),
    ('need_arsenal', 'Requires an Arsenal.', 'Требуется Арсенал.'),
    ('need_barracks', 'Requires Barracks.', 'Требуются Казармы.'),
    ('need_trade_pact', 'A trade agreement or alliance is required.', 'Нужно торговое соглашение или союз.'),
    ('no_build_permission', 'You have no building permission here.', 'У вас нет разрешения на строительство.'),
    ('no_garrison', 'Not enough units in the barracks.', 'В казармах недостаточно войск.'),
    ('no_kingdom', 'You need a kingdom.', 'Нужно королевство.'),
    ('no_port', 'Both kingdoms need a Port building.', 'Нужен Порт у обоих королевств.'),
    ('no_resources', 'Not enough resources.', 'Недостаточно ресурсов.'),
    ('no_rights', 'Your role does not allow this.', 'Ваша должность не позволяет это.'),
    ('no_wheel', 'This world has no Wheel (use the "Create: Wheel Islands" world type).', 'В этом мире нет Колеса (тип мира "Create: Wheel Islands").'),
    ('not_accepted', 'This item cannot be deposited.', 'Этот предмет нельзя сдать.'),
    ('not_adjacent', 'The plot must border your territory.', 'Участок должен граничить с вашей территорией.'),
    ('ocean', 'This plot is open sea.', 'Этот участок - открытое море.'),
    ('overworld', 'Only possible in the Overworld.', 'Возможно только в Верхнем мире.'),
    ('player_offline', 'Player not found.', 'Игрок не найден.'),
    ('plot_taken', 'This plot already belongs to someone.', 'Этот участок уже занят.'),
    ('protected', 'This land belongs to another kingdom.', 'Эта земля принадлежит другому королевству.'),
    ('reserved', 'The central plaza is neutral ground.', 'Центральная площадь - нейтральная земля.'),
    ('ship_locked', 'This ship belongs to another kingdom.', 'Этот корабль принадлежит другому королевству.'),
    ('target_in_kingdom', 'That player already has a kingdom.', 'У этого игрока уже есть королевство.'),
    ('too_many_routes', 'Too many trade routes.', 'Слишком много торговых маршрутов.'),
    ('wheel_busy', 'The Wheel is already spinning!', 'Колесо уже вращается!'),
    ('wheel_cooldown', 'The Wheel recharges: %1$s s left.', 'Колесо восстанавливается: осталось %1$s с.'),
    ('wheel_far', 'You are too far from the Wheel.', 'Вы слишком далеко от Колеса.'),
    ('wheel_rights', 'Only the King or a General may start the Wheel.', 'Колесо запускают только король или генерал.'),
    ('storage_full', 'The treasury is full - nothing was taken.', 'Казна переполнена - предметы не забраны.'),
    ('proposal_expired', 'This proposal has expired.', 'Это предложение истекло.'),
    ('castle_blocked', 'The capital site is occupied by the buildings of another kingdom.', 'Место для столицы занято постройками другого королевства.'),
    ('no_build_permission', 'You have no building permission here.', 'У вас нет разрешения на строительство.'),
]
for k, en, ru in errs:
    add('err.%s.%s' % (NS, k), en, ru)

# ---------------------------------------------------------------- UI
ui = [
    ('title', 'Kingdoms & Conquest', 'Королевства и завоевания'),
    ('accept', 'Accept', 'Принять'), ('reject', 'Reject', 'Отклонить'),
    ('accept_invite', 'Join %1$s', 'Вступить: %1$s'),
    ('active_events', 'Active world events', 'Активные мировые события'),
    ('apply', 'Set', 'Задать'), ('on', 'ON', 'ВКЛ'), ('off', 'OFF', 'ВЫКЛ'),
    ('army_header', 'Army: %1$s / %2$s   cost x%3$s   training speed x%4$s', 'Армия: %1$s / %2$s   стоимость x%3$s   скорость подготовки x%4$s'),
    ('build_header', 'Right-click a building block to use it. Place buildings inside your territory.', 'ПКМ по зданию - использовать. Ставьте здания на своей территории.'),
    ('build_perm_hint', 'Kings and Builders may always build; grant others the hammer in the Kingdom tab.', 'Король и Строитель строят всегда; остальным выдайте молоток во вкладке Королевство.'),
    ('buildings_owned', 'Buildings: %1$s', 'Здания: %1$s'),
    ('capital', 'Capital: %1$s', 'Столица: %1$s'),
    ('capital_name', 'Capital name', 'Название столицы'),
    ('claim_cost', 'Annexing a neighbouring plot costs: %1$s gold, %2$s wood, %3$s stone.', 'Присоединение соседнего участка: %1$s золота, %2$s дерева, %3$s камня.'),
    ('claim_here', 'Annex this plot', 'Присоединить этот участок'),
    ('color', 'Main colour', 'Основной цвет'),
    ('create_kingdom', 'Found kingdom', 'Основать королевство'),
    ('deploy1', 'Go x1', 'В бой x1'), ('deploy5', 'Go x5', 'В бой x5'),
    ('deposit_hand', 'Deposit held stack', 'Сдать предметы из руки'),
    ('dip_ally', 'Ally', 'Союз'), ('dip_trade', 'Trade', 'Торговля'), ('dip_pact', 'Pact', 'Договор'), ('dip_peace', 'Peace', 'Мир'),
    ('dip_war', 'WAR', 'ВОЙНА'), ('dip_break', 'Break', 'Разрыв'),
    ('diplomacy_header', 'Relations with other kingdoms (only the King can act):', 'Отношения с другими королевствами (действует только король):'),
    ('disband', 'Disband kingdom', 'Распустить королевство'),
    ('econ_info1', 'Population: %1$s. Cycle: income, upkeep and population update every economy interval.', 'Население: %1$s. Раз в цикл экономики считаются доходы, содержание и рост населения.'),
    ('econ_info2', 'Taxes come from population; plots produce by terrain; sawmill / foundry / farm add output.', 'Налоги дают жители; участки производят по рельефу; лесопилка, завод и ферма увеличивают выпуск.'),
    ('econ_info3', 'Powered industry (windmill + cogwheels) works twice as fast. Army costs food and gold.', 'Промышленность с питанием (ветряк + шестерни) работает вдвое быстрее. Армия потребляет еду и золото.'),
    ('emblem', 'Coat of arms', 'Герб'),
    ('event_condition', 'Condition: %1$s', 'Условие: %1$s'),
    ('event_duration', 'Duration: %1$s min', 'Длительность: %1$s мин'),
    ('flag', 'Flag: %1$s', 'Флаг: %1$s'),
    ('found_help1', 'Your capital is founded on the plot you stand on.', 'Столица основывается на участке, где вы стоите.'),
    ('found_help2', 'A royal castle is built and its control point set.', 'Строится королевский замок и ставится контрольная точка.'),
    ('found_help3', 'You become King and receive your flag banner.', 'Вы становитесь Королём и получаете знамя.'),
    ('found_help4', 'Tip: the 4 quadrants of the central island fit 4 kingdoms.', 'Совет: четыре четверти центрального острова вмещают четыре королевства.'),
    ('found_title', 'Found a new kingdom', 'Основание нового королевства'),
    ('gift', 'Gift', 'Отдать'), ('gift_to', 'Gift to: %1$s', 'Кому: %1$s'),
    ('history', 'Recent events', 'Последние события'),
    ('history_header', 'Chronicle (%1$s entries)', 'Летопись (записей: %1$s)'),
    ('invitations', 'Invitations: %1$s', 'Приглашения: %1$s'),
    ('invite', 'Invite', 'Пригласить'),
    ('king', 'King: %1$s', 'Король: %1$s'),
    ('kingdom_name', 'Kingdom name', 'Название королевства'),
    ('leave', 'Leave kingdom', 'Покинуть королевство'),
    ('legend_ally', 'Ally', 'Союзник'), ('legend_enemy', 'Enemy (war)', 'Противник (война)'),
    ('legend_neutral', 'Neutral', 'Нейтральная'), ('legend_own', 'Your territory', 'Ваша территория'),
    ('map_capital', 'Capital', 'Столица'), ('map_capture', 'Being captured: %1$s percent', 'Захват: %1$s процентов'),
    ('map_coords', 'X %1$s  Z %2$s', 'X %1$s  Z %2$s'),
    ('map_hint1', 'Drag: pan, wheel: zoom', 'Тащить - двигать, колесо - масштаб'),
    ('map_hint2', 'Click: select plot', 'Клик - выбрать участок'),
    ('map_hint3', 'Right click: send units', 'ПКМ - отправить войска'),
    ('map_me', 'Me', 'Я'), ('map_wheel', 'Wheel', 'Колесо'),
    ('map_none', 'Nothing selected', 'Ничего не выбрано'),
    ('map_own', 'Your kingdom', 'Ваше королевство'),
    ('map_plot', 'Plot %1$s / %2$s', 'Участок %1$s / %2$s'),
    ('map_selected', 'Selected plot', 'Выбранный участок'),
    ('member_help', 'Buttons: role, builder permission, crown, expel', 'Кнопки: должность, право строить, корона, исключить'),
    ('members', 'Members', 'Подданные'),
    ('my_role', 'You: %1$s, %2$s (%3$s points)', 'Вы: %1$s, %2$s (очков: %3$s)'),
    ('need_kingdom', 'You need a kingdom for this. Open the Kingdom tab to found one.', 'Для этого нужно королевство. Основайте его во вкладке Королевство.'),
    ('needs_arsenal', 'Requires an Arsenal', 'Требуется Арсенал'),
    ('new_worlds', '(new worlds only)', '(только новые миры)'),
    ('no_layout', 'This is not a Wheel Islands world.', 'Это не мир Wheel Islands.'),
    ('no_other_kingdoms', 'No other kingdoms yet.', 'Других королевств пока нет.'),
    ('none', 'none', 'нет'),
    ('orders', 'Orders for the selected units:', 'Приказы выбранным юнитам:'),
    ('orders_help', 'Orders apply to units in command range (signal towers extend it).', 'Приказы доходят до юнитов в зоне связи (сигнальные башни расширяют её).'),
    ('per_cycle', 'Change per economy cycle', 'Изменение за цикл экономики'),
    ('proposal_in', 'From %1$s: %2$s', 'От %1$s: %2$s'),
    ('proposal_out', 'To %1$s: %2$s (waiting)', 'Для %1$s: %2$s (ожидание)'),
    ('proposals', 'Proposals', 'Предложения'),
    ('queue', 'Training queue', 'Очередь подготовки'),
    ('queue_empty', 'Nobody is training.', 'Никто не обучается.'),
    ('relations', 'Relations', 'Отношения'),
    ('release', 'Release', 'Отказаться'),
    ('rename', 'Rename', 'Назвать'),
    ('route_help', 'Routes pay gold every cycle; trade ships unload cargo at ports for extra income.', 'Маршруты приносят золото каждый цикл; торговые корабли разгружаются в портах и дают доп. доход.'),
    ('route_own', 'Route between own ports', 'Между своими портами'),
    ('route_to', 'Route to %1$s', 'Маршрут: %1$s'),
    ('routes', 'Trade routes', 'Торговые маршруты'),
    ('selection', 'Selected unit types (click to toggle):', 'Выбранные типы юнитов (клик - переключить):'),
    ('settings_note', 'Values are saved to config/wheelislands.json.', 'Значения сохраняются в config/wheelislands.json.'),
    ('settings_op', 'Settings (operator)', 'Настройки (оператор)'),
    ('settings_ro', 'Settings (read only - operators only)', 'Настройки (только чтение - нужны права оператора)'),
    ('spin', 'SPIN THE WHEEL', 'ЗАПУСТИТЬ КОЛЕСО'),
    ('start_territory', 'Starting territory', 'Стартовая территория'),
    ('stat_army', 'Army: %1$s / %2$s', 'Армия: %1$s / %2$s'),
    ('stat_population', 'Population: %1$s', 'Население: %1$s'),
    ('stat_record', 'Victories %1$s, defeats %2$s', 'Побед: %1$s, поражений: %2$s'),
    ('stat_territories', 'Territories: %1$s', 'Территорий: %1$s'),
    ('terr_header', 'Name - level / population / housing / jobs / fortress', 'Название - уровень / население / жильё / работа / крепость'),
    ('terr_line', 'Lv %1$s  pop %2$s/%3$s  jobs %4$s  fort %5$s', 'Ур. %1$s  нас. %2$s/%3$s  раб. %4$s  креп. %5$s'),
    ('toggle_select', 'Click to select / deselect', 'Клик - выбрать / снять'),
    ('treasury', 'Treasury', 'Казна'),
    ('treasury_cap', 'Treasury (storage limit per resource: %1$s)', 'Казна (предел хранения каждого ресурса: %1$s)'),
    ('under_attack', 'UNDER ATTACK', 'АТАКА'),
    ('unit_stats', 'Health %1$s  Damage %2$s  Armor %3$s  Speed %4$s', 'Здоровье %1$s  Урон %2$s  Броня %3$s  Скорость %4$s'),
    ('unit_train', 'Training %1$s s  Upkeep: %2$s food, %3$s gold', 'Подготовка %1$s с  Содержание: еда %2$s, золото %3$s'),
    ('units', 'Deployed units', 'Развёрнутые юниты'),
    ('upgrade', 'Upgrade', 'Улучшить'),
    ('upgrade_cost', 'Upgrade cost', 'Стоимость улучшения'),
    ('wheel_absent', 'No Wheel in this world', 'В этом мире нет Колеса'),
    ('wheel_click_hint', 'Click a sector to see its event.', 'Нажмите на сектор, чтобы увидеть событие.'),
    ('wheel_cooldown', 'Recharging: %1$s', 'Восстановление: %1$s'),
    ('wheel_cost', 'Cost per spin: %1$s gold from the treasury', 'Стоимость запуска: %1$s золота из казны'),
    ('wheel_help', 'Result is chosen by the server. Stand near the Wheel.', 'Результат выбирает сервер. Подойдите к Колесу.'),
    ('wheel_ready', 'Ready to spin', 'Готово к запуску'),
    ('wheel_spinning', 'The Wheel is spinning...', 'Колесо вращается...'),
    ('withdraw', 'Take %1$s', 'Взять %1$s'),
]
for k, en, ru in ui:
    add('ui.%s.%s' % (NS, k), en, ru)
for i, (en, ru) in enumerate([('Plain', 'Без узора'), ('Bottom stripe', 'Нижняя полоса'), ('Top stripe', 'Верхняя полоса'), ('Saltire', 'Косой крест'), ('Fess', 'Средняя полоса'),
                              ('Roundel', 'Круг'), ('Gradient', 'Градиент'), ('Flower', 'Цветок'), ('Cross', 'Крест'), ('Border', 'Кайма')]):
    add('ui.%s.flag.%d' % (NS, i), en, ru)
for i, (en, ru, d_en, d_ru) in enumerate([
    ('Small', 'Малая', '1 plot (capital). Full starting treasury.', '1 участок (столица). Полная стартовая казна.'),
    ('Medium', 'Средняя', '5 plots. 75 percent of the starting treasury.', '5 участков. 75 процентов стартовой казны.'),
    ('Large', 'Большая', '9 plots. 50 percent of the starting treasury.', '9 участков. 50 процентов стартовой казны.')]):
    add('ui.%s.size.%d' % (NS, i), en, ru)
    add('ui.%s.size_desc.%d' % (NS, i), d_en, d_ru)
for k, en, ru in [('kingdom', 'Kingdom', 'Королевство'), ('map', 'Map', 'Карта'), ('army', 'Army', 'Армия'), ('economy', 'Economy', 'Экономика'),
                  ('diplomacy', 'Diplomacy', 'Дипломатия'), ('territories', 'Territories', 'Территории'), ('build', 'Building', 'Строительство'),
                  ('wheel', 'Wheel', 'Колесо'), ('history', 'History', 'История'), ('settings', 'Settings', 'Настройки')]:
    add('ui.%s.tab.%s' % (NS, k), en, ru)

# ---------------------------------------------------------------- config option names (RU only; EN is derived from the field name)
cfg_ru = {
    'centralIslandSize': 'Размер центрального острова', 'snowIslandSize': 'Размер снежного острова', 'jungleIslandSize': 'Размер джунглевого острова',
    'desertIslandSize': 'Размер пустынного острова', 'mushroomIslandSize': 'Размер грибного острова', 'forestIslandSize': 'Размер лесного острова',
    'mountainIslandSize': 'Размер горного острова', 'islandRingRadius': 'Радиус кольца островов', 'maxPlayers': 'Максимум игроков',
    'maxKingdoms': 'Максимум королевств', 'kingdomMaxTerritories': 'Максимум территорий королевства', 'maxArmySize': 'Максимальная численность армии',
    'maxLiveUnits': 'Максимум развёрнутых юнитов на сервере', 'hireCostMultiplier': 'Множитель стоимости найма', 'trainingSpeed': 'Скорость подготовки войск',
    'armyUpkeepMultiplier': 'Множитель содержания армии', 'commandRange': 'Дальность командования', 'signalTowerRange': 'Радиус сигнальных башен',
    'aiThinkInterval': 'Интервал ИИ (тики)', 'plotChunks': 'Размер участка (чанков)', 'captureSpeed': 'Скорость захвата территорий',
    'captureRadius': 'Радиус захвата', 'capitalCaptureFactor': 'Сложность захвата столицы', 'warBlockBreaking': 'Разрушение блоков врага на войне',
    'pvpOnlyAtWar': 'PvP только на войне', 'claimCostGold': 'Присоединение: золото', 'claimCostWood': 'Присоединение: дерево', 'claimCostStone': 'Присоединение: камень',
    'economyIntervalSeconds': 'Интервал экономики (сек)', 'taxRate': 'Налоговая ставка', 'productionMultiplier': 'Множитель производства',
    'wheelCooldownMinutes': 'Перезарядка Колеса (мин)', 'wheelSpinSeconds': 'Время вращения Колеса (сек)', 'wheelCostGold': 'Стоимость запуска Колеса (золото)',
    'eventDurationMultiplier': 'Множитель длительности событий', 'wheelKingOrGeneralOnly': 'Колесо только для короля и генерала', 'wheelUseRange': 'Дальность запуска Колеса',
    'enableKingdoms': 'Система королевств', 'enableTerritories': 'Система территорий', 'enableWar': 'Система войны', 'enableArmies': 'Армии',
    'enableEconomy': 'Экономика', 'enableMechanics': 'Механическая энергия', 'enableShips': 'Корабли', 'enableWheel': 'Колесо событий', 'enableCastleBuilder': 'Автопостройка замка', 'enableCannons': 'Пушки', 'cannonRange': 'Дальность пушек',
    'cannonDamage': 'Урон пушек', 'cannonCooldownTicks': 'Перезарядка пушек (тики)',
}
cfg_en = {
    'centralIslandSize': 'Central island size', 'snowIslandSize': 'Snow island size', 'jungleIslandSize': 'Jungle island size',
    'desertIslandSize': 'Desert island size', 'mushroomIslandSize': 'Mushroom island size', 'forestIslandSize': 'Forest island size',
    'mountainIslandSize': 'Mountain island size', 'islandRingRadius': 'Island ring radius', 'maxPlayers': 'Maximum players',
    'maxKingdoms': 'Maximum kingdoms', 'kingdomMaxTerritories': 'Maximum territories per kingdom', 'maxArmySize': 'Maximum army size',
    'maxLiveUnits': 'Maximum deployed units per server', 'hireCostMultiplier': 'Hire cost multiplier', 'trainingSpeed': 'Training speed',
    'armyUpkeepMultiplier': 'Army upkeep multiplier', 'commandRange': 'Command range', 'signalTowerRange': 'Signal tower range',
    'aiThinkInterval': 'AI think interval (ticks)', 'plotChunks': 'Plot size (chunks)', 'captureSpeed': 'Territory capture speed',
    'captureRadius': 'Capture radius', 'capitalCaptureFactor': 'Capital capture difficulty', 'warBlockBreaking': 'Enemies may break blocks at war',
    'pvpOnlyAtWar': 'PvP only at war', 'claimCostGold': 'Annex cost: gold', 'claimCostWood': 'Annex cost: wood', 'claimCostStone': 'Annex cost: stone',
    'economyIntervalSeconds': 'Economy interval (seconds)', 'taxRate': 'Tax rate', 'productionMultiplier': 'Production multiplier',
    'wheelCooldownMinutes': 'Wheel cooldown (minutes)', 'wheelSpinSeconds': 'Wheel spin time (seconds)', 'wheelCostGold': 'Wheel start cost (gold)',
    'eventDurationMultiplier': 'Event duration multiplier', 'wheelKingOrGeneralOnly': 'Wheel: king and general only', 'wheelUseRange': 'Wheel use range',
    'enableKingdoms': 'Kingdom system', 'enableTerritories': 'Territory system', 'enableWar': 'War system', 'enableArmies': 'Armies',
    'enableEconomy': 'Economy', 'enableMechanics': 'Mechanical power', 'enableShips': 'Ships', 'enableWheel': 'Wheel of events', 'enableCastleBuilder': 'Automatic castle building', 'enableCannons': 'Cannons', 'cannonRange': 'Cannon range',
    'cannonDamage': 'Cannon damage', 'cannonCooldownTicks': 'Cannon reload (ticks)',
}
missing = sorted(set(cfg_ru) - set(cfg_en))
if missing:
    raise SystemExit('cfg_en is missing labels for: %s' % ', '.join(missing))
for k, v in cfg_ru.items():
    T['cfg.%s.%s' % (NS, k)] = (cfg_en[k], v)

en = {k: v[0] for k, v in T.items() if v[0] is not None}
ru = {k: v[1] for k, v in T.items()}
os.makedirs(OUT, exist_ok=True)
json.dump(en, open(os.path.join(OUT, 'en_us.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
json.dump(ru, open(os.path.join(OUT, 'ru_ru.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
print('en keys:', len(en), 'ru keys:', len(ru))

# ---------------------------------------------------------------- coverage check against the Java sources
src = ''
for dp, _, fs in os.walk(os.path.join(ROOT, 'src')):
    for f in fs:
        if f.endswith('.java'):
            src += open(os.path.join(dp, f), encoding='utf-8').read()
used = set(re.findall(r'"((?:ui|msg|err|title|treaty|build|log|island|unit|event|rank)\.wheelislands\.[A-Za-z_.0-9]+)"', src))
missing = sorted(k for k in used if k not in en and not k.endswith('.'))
print('missing static keys:', missing)
