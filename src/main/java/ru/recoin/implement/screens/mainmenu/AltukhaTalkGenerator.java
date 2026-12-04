package ru.recoin.implement.screens.mainmenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

final class AltukhaTalkGenerator {
    private static final List<String> OPENERS = List.of("", "", "", "", "Слушай, ", "Знаешь, ", "Кстати, ", "Вот думаю: ", "Скажи честно: ", "Пока не забыла: ",
            "Только не смейся: ", "Я тут подумала: ", "Вопрос на миллион: ", "Между нами: ", "Серьёзно, ", "Эй, ", "Ну что, ", "Погоди, ", "Смотри, ", "В общем, ",
            "Давно хотела сказать: ", "Пока ты тут: ", "Раз уж мы дома: ", "Без шуток: ");
    private static final List<String> FOOD_ACC = List.of("пиццу", "блины", "пасту", "омлет", "суп с лапшой", "шарлотку", "сырники", "рагу", "плов", "картошку с грибами",
            "печенье", "вафли", "тосты", "гренки", "борщ", "пельмени", "тыквенный пирог", "яблочный пирог", "жареный рис", "бутерброды", "оладьи", "салат с курицей", "какао", "горячий шоколад", "мороженое");
    private static final List<String> ITEM_ACC = List.of("новый торшер", "мягкое кресло", "большой диван", "книжную полку", "ещё один ковёр", "огромное растение", "старый джукбокс", "телевизор побольше",
            "новую лежанку", "вторую миску", "шкаф для косметики", "ещё один камин", "картину с закатом", "окно с видом на космос", "окно со снегом", "бочку для всякого хлама",
            "сундук для трофеев", "маяк", "стол для ужинов", "пару стульев", "кровать помягче", "лампу на стену", "ткацкий станок", "нотный блок");
    private static final List<String> ITEM_NOM = List.of("новый торшер", "мягкое кресло", "большой диван", "книжная полка", "ещё один ковёр", "огромное растение", "старый джукбокс", "телевизор побольше",
            "новая лежанка", "вторая миска", "шкаф для косметики", "ещё один камин", "картина с закатом", "окно с видом на космос", "бочка для хлама", "сундук для трофеев", "маяк", "стол для ужинов");
    private static final List<String> PLACES = List.of("у окна", "возле лестницы", "на втором этаже", "рядом с камином", "в углу", "у двери", "у дальней стены", "посреди комнаты", "на первом этаже", "у телевизора", "рядом с кроватью");
    private static final List<String> MOVIES = List.of("пиратов", "космос", "драконов", "ограбление банка", "говорящего кота", "зомби", "гонки", "рыцарей", "роботов", "подводную лодку", "детективов", "магов", "шахтёров", "древний храм", "конец света");
    private static final List<String> EXTRA_ACTS = List.of("устроить уборку", "перекрасить стены", "сменить ковры", "разобрать все сундуки", "построить ещё этаж", "выбить что-нибудь в рулетке", "повесить новые картины",
            "поменять всю мебель местами", "устроить день без рулетки", "поиграть с питомцами", "послушать пластинки", "почитать вслух", "лечь спать пораньше", "не спать до утра", "посидеть у камина",
            "посчитать все наши коины", "назвать питомцев заново", "сходить посмотреть на закат", "устроить вечер настолок", "испечь что-нибудь на всех");
    private static final List<String> PROPOSALS = List.of("Давай {act}?", "Может, {act}?", "Хочу сегодня {act}. Ты со мной?", "Есть идея: {act}. Что скажешь?", "Мне кажется, пора {act}.", "Давно хотела {act}.", "А давай {act}, пока никто не мешает?", "Сегодня хороший день, чтобы {act}.");
    private static final List<String> PLACEMENTS = List.of("Как тебе {item} {place}?", "Представь: {item} {place}. Нормально?", "Мне кажется, {item} {place} смотрелся бы классно. Согласен?", "Что думаешь про такое: {item} {place}?", "Нам бы сюда {item} {place}. Или нет?");
    private static final List<String> CHOICES = List.of("Что выбираешь: {a} или {b}?", "Если выбирать одно: {a} или {b}?", "Только честно: {a} или {b}?", "Сегодня {a} или {b}?");
    private static final List<String> MOMENTS = List.of("вчера", "сегодня утром", "ночью", "пока ты спал", "пока ты был в рулетке", "на днях", "час назад", "днём", "вечером", "прямо перед твоим приходом", "на прошлой неделе", "только что");
    private static final List<String> DEEDS = List.of("пересчитала все коины", "поговорила с питомцем о жизни", "переставила половину вещей", "нашла что-то странное в сундуке", "уснула прямо на ковре", "придумала новый рецепт",
            "час смотрела в окно", "спела на весь дом", "пыталась починить джукбокс", "читала старые записки", "нарисовала наш дом", "станцевала на лестнице", "разобрала одну полку", "вспомнила смешную историю", "сожгла тост",
            "нашла потерянный мячик", "помыла все миски", "поменяла лампу", "спряталась от питомцев", "считала ступеньки", "написала список покупок", "придумала имя для дома", "смотрела какой-то глупый фильм", "заварила слишком крепкий чай");
    private static final List<String> SUFFIXES = List.of("И мне понравилось.", "Не спрашивай зачем.", "Ты бы видел.", "Было неплохо.", "Никому не рассказывай.", "Зря, наверное.", "Рекомендую.", "Теперь думаю, что с этим делать.");
    private static final List<String> PET_LINES = List.of("{pet} опять смотрит на миску.", "{pet} сегодня какой-то задумчивый.", "По-моему, {pet} что-то замышляет.", "{pet} весь день ходит за мной.", "{pet} опять улёгся в самом проходе.",
            "Кажется, {pet} тебя любит больше, чем меня.", "{pet} сегодня слишком бодрый.", "Смотрю на то, как спит {pet}, и успокаиваюсь.", "{pet} снова утащил мячик.", "У меня ощущение, что {pet} всё понимает.");
    private static final List<String> COUPLE_LIKES = List.of("смеёшься над своими же шутками", "гладишь питомцев", "споришь с рулеткой", "думаешь, что я не вижу", "выбираешь мебель целый час", "засыпаешь с открытым ртом", "пытаешься готовить",
            "радуешься редкому дропу", "ходишь по дому без дела", "защищаешь свои сундуки", "танцуешь под джукбокс", "приносишь мне чай", "хмуришься над аукционом", "называешь питомцев смешными именами", "обнимаешь меня со спины");
    private static final List<String> COUPLE_MEMORIES = List.of("сожгли первый ужин", "вешали первую картину", "покупали диван", "спорили из-за ковра", "смотрели на закат из окна", "ночью слушали пластинки", "выбирали имя питомцу", "строили второй этаж",
            "застряли на лестнице", "танцевали на кухне", "уснули перед телевизором", "кормили питомцев в три ночи", "придумывали планы на будущее", "вместе разбирали сундуки", "впервые ужинали за столом");
    private static final List<String> COUPLE_LINES_LIKE = List.of("Мне нравится, когда ты {like}.", "Обожаю, как ты {like}.", "Ты такой милый, когда {like}.", "Я улыбаюсь каждый раз, когда ты {like}.");
    private static final List<String> COUPLE_LINES_MEMORY = List.of("Помнишь, как мы {memory}?", "Я сегодня вспомнила, как мы {memory}.", "Мне нравится тот вечер, когда мы {memory}.", "Давай повторим тот день, когда мы {memory}?");

    private static final Pools YES_NO = new Pools(
            List.of("Давай", "С удовольствием", "Я за", "Конечно", "Отличная мысль", "Почему бы и нет", "Уговорила", "Прямо сейчас"),
            List.of("Хорошо, тогда договорились.", "Вот и отлично.", "Я знала, что ты согласишься.", "Запомнил? Ты обещал.", "Ура. Это будет хорошо.", "Так и думала, что тебе понравится.", "Ловлю на слове.", "Вот за это я тебя и ценю."),
            List.of("Только если ты всё сделаешь", "А мне за это что?", "Сначала рулетка", "Если останутся коины", "Только не сегодня, шучу", "Спроси у питомцев", "Ладно, но я командую"),
            List.of("Вот хитрый.", "Ну ты и торговец.", "Посмотрим, кто кого.", "Смешно. Почти.", "Запишу это тебе в долг.", "Ладно, принято.", "Питомцы уже согласны."),
            List.of("Нет, не хочу", "Не сейчас", "Мне лень", "Обойдёмся", "Отстань немного", "Плохая идея"),
            List.of("Ну и ладно.", "Как скажешь. Но я запомню.", "Скучный ты сегодня.", "Хорошо, спрошу завтра ещё раз.", "Жаль.", "Обидно, но переживу."));
    private static final Pools CHOICE = new Pools(
            List.of("Первое", "Конечно, первое", "Первое, без вопросов", "Я за первое"),
            List.of("Хороший выбор.", "Так и думала.", "Совпало, я тоже за это.", "Мне нравится ход твоих мыслей.", "Договорились."),
            List.of("Давай оба", "Второе, но с условием", "Что угодно, если с тобой", "Кинем монетку"),
            List.of("Жадный, но мне нравится.", "Условия потом обсудим.", "Ого. Сладко сказано.", "Монетка у тебя в сундуке, ищи."),
            List.of("Ничего из этого", "Оба так себе", "Мне всё равно"),
            List.of("С тобой сложно.", "Придирчивый какой.", "Ну и выбирай тогда сам.", "Хоть бы подумал для вида."));
    private static final Pools REACT = new Pools(
            List.of("Расскажи подробнее", "Ты меня удивляешь", "Это мило", "Хочу так же", "Обожаю такое", "Правда?", "Ничего себе"),
            List.of("Потом расскажу, за чаем.", "Да я и сама удивляюсь.", "Спасибо, мне приятно.", "Вот, а ты не верил.", "Правда. Клянусь питомцами.", "Значит, в следующий раз вместе."),
            List.of("Опять ты за своё", "Это подозрительно", "Надо это снять на видео", "Я никому не скажу. Наверное", "Звучит как план злодея"),
            List.of("А что такого?", "Подозрительно тут только ты.", "Только попробуй.", "Ну спасибо, друг.", "Может, я и злодей."),
            List.of("Мне неинтересно", "Зачем ты мне это говоришь", "Угу", "Ясно"),
            List.of("Понятно всё с тобой.", "Просто поделилась.", "Вот и поговорили.", "Ладно, не буду мешать."));
    private static final Pools COUPLE = new Pools(
            List.of("И мне это нравится", "Я тоже это помню", "Ты лучшая", "Иди сюда", "Я счастлив с тобой", "Не хочу, чтобы это заканчивалось"),
            List.of("Перестань, я краснею.", "Я тоже. Очень.", "Хорошо, что мы вместе.", "Вот поэтому я здесь.", "Не заканчивается же.", "Спасибо, что ты есть."),
            List.of("Я так не делаю", "Ты всё придумала", "Тебе показалось", "Это был не я"),
            List.of("Делаешь, и ещё как.", "Ничего я не придумала.", "Мне никогда не кажется.", "Ага, конечно."),
            List.of("Не начинай", "Давай потом", "Я занят"),
            List.of("Ладно. Но я подожду.", "Хорошо, потом.", "Вечно ты занят."));

    private AltukhaTalkGenerator() {
    }

    private static String any(Random random, List<String> list) {
        return list.get(random.nextInt(list.size()));
    }

    private static String act(Random random, List<String> pets) {
        return switch (random.nextInt(5)) {
            case 0 -> "приготовить " + any(random, FOOD_ACC);
            case 1 -> "купить " + any(random, ITEM_ACC);
            case 2 -> "посмотреть кино про " + any(random, MOVIES);
            case 3 -> "поставить " + any(random, ITEM_ACC) + " " + any(random, PLACES);
            default -> any(random, EXTRA_ACTS);
        };
    }

    private static String lowerFirst(String text) {
        return text.isEmpty() ? text : Character.toLowerCase(text.charAt(0)) + text.substring(1);
    }

    private static AltukhaTalk.Topic build(Random random, String opener, String line, Pools pools) {
        String full = opener.isEmpty() ? line : opener + (line.startsWith("{") ? line : lowerFirst(line));
        List<AltukhaTalk.Reply> replies = new ArrayList<>();
        replies.add(new AltukhaTalk.Reply(any(random, pools.warm), any(random, pools.warmAnswers), 2));
        replies.add(new AltukhaTalk.Reply(any(random, pools.joke), any(random, pools.jokeAnswers), 1));
        replies.add(new AltukhaTalk.Reply(any(random, pools.cold), any(random, pools.coldAnswers), -1));
        java.util.Collections.shuffle(replies, random);
        return new AltukhaTalk.Topic(full, replies);
    }

    static AltukhaTalk.Topic generate(Random random, boolean couple, List<String> pets) {
        String opener = any(random, OPENERS);
        int kind = random.nextInt(couple ? 7 : 5);
        return switch (kind) {
            case 0 -> build(random, opener, any(random, PROPOSALS).replace("{act}", act(random, pets)), YES_NO);
            case 1 -> build(random, opener, any(random, PLACEMENTS).replace("{item}", any(random, ITEM_NOM)).replace("{place}", any(random, PLACES)), YES_NO);
            case 2 -> {
                String a = random.nextBoolean() ? any(random, FOOD_ACC) : act(random, pets);
                String b;
                do {
                    b = random.nextBoolean() ? any(random, FOOD_ACC) : act(random, pets);
                } while (b.equals(a));
                yield build(random, opener, any(random, CHOICES).replace("{a}", a).replace("{b}", b), CHOICE);
            }
            case 3 -> build(random, opener, "Я " + any(random, MOMENTS) + " " + any(random, DEEDS) + ". " + any(random, SUFFIXES), REACT);
            case 4 -> {
                if (pets.isEmpty()) yield build(random, opener, "Нам нужен питомец. Я " + any(random, MOMENTS) + " " + any(random, DEEDS) + " от скуки.", REACT);
                yield build(random, "", any(random, PET_LINES).replace("{pet}", any(random, pets)), REACT);
            }
            case 5 -> build(random, opener, any(random, COUPLE_LINES_LIKE).replace("{like}", any(random, COUPLE_LIKES)), COUPLE);
            default -> build(random, opener, any(random, COUPLE_LINES_MEMORY).replace("{memory}", any(random, COUPLE_MEMORIES)), COUPLE);
        };
    }

    private record Pools(List<String> warm, List<String> warmAnswers, List<String> joke, List<String> jokeAnswers, List<String> cold, List<String> coldAnswers) {
    }
}
