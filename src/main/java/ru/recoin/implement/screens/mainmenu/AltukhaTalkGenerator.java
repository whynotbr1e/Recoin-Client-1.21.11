package ru.recoin.implement.screens.mainmenu;

import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;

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

    private static final List<String> OPENERS_EN = List.of("", "", "", "", "Listen, ", "You know, ", "By the way, ", "I'm thinking: ", "Be honest: ", "Before I forget: ",
            "Don't laugh: ", "I just thought: ", "Million-dollar question: ", "Between us: ", "Seriously, ", "Hey, ", "So, ", "Wait, ", "Look, ", "Anyway, ",
            "I've been meaning to say: ", "While you're here: ", "Since we're home: ", "No kidding: ");
    private static final List<String> FOOD_EN = List.of("pizza", "pancakes", "pasta", "an omelet", "noodle soup", "apple cake", "cheese pancakes", "stew", "pilaf", "potatoes with mushrooms",
            "cookies", "waffles", "toast", "croutons", "borscht", "dumplings", "pumpkin pie", "apple pie", "fried rice", "sandwiches", "fritters", "chicken salad", "cocoa", "hot chocolate", "ice cream");
    private static final List<String> ITEM_EN = List.of("a new floor lamp", "a soft armchair", "a big sofa", "a bookshelf", "another rug", "a giant plant", "an old jukebox", "a bigger TV",
            "a new pet bed", "a second bowl", "a cosmetics wardrobe", "another fireplace", "a sunset painting", "a space-view window", "a snowy window", "a barrel for random stuff",
            "a trophy chest", "a beacon", "a dinner table", "a couple of chairs", "a softer bed", "a wall lamp", "a loom", "a note block");
    private static final List<String> PLACES_EN = List.of("by the window", "near the stairs", "on the second floor", "next to the fireplace", "in the corner", "by the door", "against the far wall", "in the middle of the room", "on the first floor", "by the TV", "next to the bed");
    private static final List<String> MOVIES_EN = List.of("pirates", "outer space", "dragons", "a bank heist", "a talking cat", "zombies", "racing", "knights", "robots", "a submarine", "detectives", "mages", "miners", "an ancient temple", "the end of the world");
    private static final List<String> EXTRA_ACTS_EN = List.of("clean up the house", "repaint the walls", "swap out the rugs", "organize all the chests", "build another floor", "win something in roulette", "hang new paintings",
            "rearrange all the furniture", "have a no-roulette day", "play with the pets", "listen to records", "read out loud", "go to bed early", "stay up until morning", "sit by the fireplace",
            "count all our coins", "rename the pets", "go watch the sunset", "have a board game night", "bake something for everyone");
    private static final List<String> PROPOSALS_EN = List.of("Let's {act}?", "Maybe we could {act}?", "I want to {act} today. You in?", "Idea: let's {act}. What do you say?", "I think it's time to {act}.", "I've been wanting to {act}.", "How about we {act} while nobody's bothering us?", "Today is a great day to {act}.");
    private static final List<String> PLACEMENTS_EN = List.of("How about {item} {place}?", "Picture this: {item} {place}. Nice, right?", "I think {item} {place} would look awesome. Agree?", "What do you think about {item} {place}?", "We could use {item} {place}. Or no?");
    private static final List<String> CHOICES_EN = List.of("Which do you pick: {a} or {b}?", "If you could only pick one: {a} or {b}?", "Be honest: {a} or {b}?", "Today: {a} or {b}?");
    private static final List<String> MOMENTS_EN = List.of("yesterday", "this morning", "last night", "while you were asleep", "while you were on roulette", "the other day", "an hour ago", "this afternoon", "this evening", "right before you arrived", "last week", "just now");
    private static final List<String> DEEDS_EN = List.of("counted all our coins", "talked to a pet about life", "rearranged half our stuff", "found something weird in a chest", "fell asleep right on the rug", "came up with a new recipe",
            "stared out the window for an hour", "sang at the top of my lungs", "tried to fix the jukebox", "read some old notes", "drew our house", "danced on the stairs", "organized one shelf", "remembered a funny story", "burned some toast",
            "found a lost ball", "washed all the bowls", "changed a lamp", "hid from the pets", "counted the steps", "wrote a shopping list", "came up with a name for the house", "watched some silly movie", "brewed tea way too strong");
    private static final List<String> SUFFIXES_EN = List.of("And I liked it.", "Don't ask why.", "You should've seen it.", "It wasn't bad.", "Don't tell anyone.", "Probably shouldn't have.", "Would recommend.", "Now I'm wondering what to do with that.");
    private static final List<String> PET_LINES_EN = List.of("{pet} is staring at the bowl again.", "{pet} looks super thoughtful today.", "I think {pet} is plotting something.", "{pet} has been following me all day.", "{pet} laid down right in the walkway again.",
            "I think {pet} likes you more than me.", "{pet} is way too energetic today.", "Watching {pet} sleep is so calming.", "{pet} stole the ball again.", "I get the feeling {pet} understands everything.");
    private static final List<String> COUPLE_LIKES_EN = List.of("laugh at your own jokes", "pet the animals", "argue with roulette", "think I'm not looking", "pick furniture for a whole hour", "fall asleep with your mouth open", "try to cook",
            "celebrate a rare drop", "wander around the house aimlessly", "guard your chests", "dance to the jukebox", "bring me tea", "frown at the auction house", "give the pets funny names", "hug me from behind");
    private static final List<String> COUPLE_MEMORIES_EN = List.of("burned our first dinner", "hung our first painting", "bought the sofa", "argued over the rug", "watched the sunset from the window", "listened to records at night", "picked a name for a pet", "built the second floor",
            "got stuck on the stairs", "danced in the kitchen", "fell asleep in front of the TV", "fed the pets at 3 AM", "made plans for the future", "sorted chests together", "had our first dinner at the table");
    private static final List<String> COUPLE_LINES_LIKE_EN = List.of("I love it when you {like}.", "I adore how you {like}.", "You're so cute when you {like}.", "I smile every time you {like}.");
    private static final List<String> COUPLE_LINES_MEMORY_EN = List.of("Remember when we {memory}?", "Today I remembered how we {memory}.", "I love that evening when we {memory}.", "Let's repeat the day we {memory}?");

    private static final Pools YES_NO_EN = new Pools(
            List.of("Let's do it", "Gladly", "I'm in", "Of course", "Great idea", "Why not", "You convinced me", "Right now"),
            List.of("Great, it's a deal.", "Awesome.", "I knew you'd agree.", "Remember? You promised.", "Yay! This will be fun.", "Thought you'd like it.", "Holding you to that.", "That's why I appreciate you."),
            List.of("Only if you do everything", "What's in it for me?", "Roulette first", "If we have coins left", "Not today, kidding", "Ask the pets", "Fine, but I'm in charge"),
            List.of("Sly as ever.", "Quite the negotiator.", "We'll see about that.", "Funny. Almost.", "Adding that to your tab.", "Fair enough.", "The pets already agree."),
            List.of("No, I'm good", "Not right now", "Too lazy", "We'll manage without", "Give me a break", "Bad idea"),
            List.of("Suit yourself.", "Whatever you say. I'll remember.", "You're boring today.", "Fine, I'll ask again tomorrow.", "Shame.", "Ouch, but I'll survive."));
    private static final Pools CHOICE_EN = new Pools(
            List.of("The first one", "Definitely the first", "First, no question", "I vote first"),
            List.of("Good choice.", "I figured.", "Same, I'm for that too.", "I like how you think.", "Deal."),
            List.of("Both", "Second, with a catch", "Anything if it's with you", "Flip a coin"),
            List.of("Greedy, but I like it.", "We'll talk terms later.", "Whoa. Smooth talker.", "The coin's in your chest, go look."),
            List.of("Neither", "Both are meh", "I don't care"),
            List.of("You're tough to please.", "So picky.", "Pick yourself then.", "Could've at least pretended to think."));
    private static final Pools REACT_EN = new Pools(
            List.of("Tell me more", "You surprise me", "That's sweet", "I want to do that too", "I love that", "Really?", "No way"),
            List.of("I'll tell you over tea later.", "I surprise myself too.", "Thanks, that's nice to hear.", "See, and you didn't believe me.", "Really. Swear on the pets.", "Next time we'll do it together."),
            List.of("There you go again", "That sounds suspicious", "We need this on video", "I won't tell anyone. Probably", "Sounds like a villain plan"),
            List.of("What's wrong with that?", "You're the suspicious one here.", "Don't you dare.", "Gee, thanks.", "Maybe I am a villain."),
            List.of("Not interested", "Why are you telling me this", "Uh-huh", "Sure"),
            List.of("Got it.", "Just sharing.", "Great talk.", "Fine, I won't bother you."));
    private static final Pools COUPLE_EN = new Pools(
            List.of("I like it too", "I remember that too", "You're the best", "Come here", "I'm happy with you", "I don't want this to end"),
            List.of("Stop, I'm blushing.", "Me too. Really.", "I'm glad we're together.", "That's why I'm here.", "It's not ending.", "Thank you for being here."),
            List.of("I don't do that", "You made that up", "You imagined it", "That wasn't me"),
            List.of("You totally do.", "I didn't make anything up.", "I never imagine things.", "Yeah, sure."),
            List.of("Don't start", "Maybe later", "I'm busy"),
            List.of("Fine. I'll wait.", "Alright, later.", "You're always busy."));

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

    private static String actEn(Random random) {
        return switch (random.nextInt(5)) {
            case 0 -> "cook " + any(random, FOOD_EN);
            case 1 -> "buy " + any(random, ITEM_EN);
            case 2 -> "watch a movie about " + any(random, MOVIES_EN);
            case 3 -> "put " + any(random, ITEM_EN) + " " + any(random, PLACES_EN);
            default -> any(random, EXTRA_ACTS_EN);
        };
    }

    private static String lowerFirst(String text) {
        return text.isEmpty() ? text : Character.toLowerCase(text.charAt(0)) + text.substring(1);
    }

    private static String lowerFirstEn(String text) {
        if (text.isEmpty()) return text;
        if (text.startsWith("I ") || text.startsWith("I'")) return text;
        return Character.toLowerCase(text.charAt(0)) + text.substring(1);
    }

    private static AltukhaTalk.Topic build(Random random, String opener, String line, Pools pools, boolean english) {
        String full = opener.isEmpty() ? line : opener + (line.startsWith("{") ? line : (english ? lowerFirstEn(line) : lowerFirst(line)));
        List<AltukhaTalk.Reply> replies = new ArrayList<>();
        replies.add(new AltukhaTalk.Reply(any(random, pools.warm), any(random, pools.warmAnswers), 2));
        replies.add(new AltukhaTalk.Reply(any(random, pools.joke), any(random, pools.jokeAnswers), 1));
        replies.add(new AltukhaTalk.Reply(any(random, pools.cold), any(random, pools.coldAnswers), -1));
        java.util.Collections.shuffle(replies, random);
        return new AltukhaTalk.Topic(full, replies);
    }

    static AltukhaTalk.Topic generate(Random random, boolean couple, List<String> pets) {
        if (!MenuDescriptionLocalizer.isRussian()) {
            return generateEn(random, couple, pets);
        }
        String opener = any(random, OPENERS);
        int kind = random.nextInt(couple ? 7 : 5);
        return switch (kind) {
            case 0 -> build(random, opener, any(random, PROPOSALS).replace("{act}", act(random, pets)), YES_NO, false);
            case 1 -> build(random, opener, any(random, PLACEMENTS).replace("{item}", any(random, ITEM_NOM)).replace("{place}", any(random, PLACES)), YES_NO, false);
            case 2 -> {
                String a = random.nextBoolean() ? any(random, FOOD_ACC) : act(random, pets);
                String b;
                do {
                    b = random.nextBoolean() ? any(random, FOOD_ACC) : act(random, pets);
                } while (b.equals(a));
                yield build(random, opener, any(random, CHOICES).replace("{a}", a).replace("{b}", b), CHOICE, false);
            }
            case 3 -> build(random, opener, "Я " + any(random, MOMENTS) + " " + any(random, DEEDS) + ". " + any(random, SUFFIXES), REACT, false);
            case 4 -> {
                if (pets.isEmpty()) yield build(random, opener, "Нам нужен питомец. Я " + any(random, MOMENTS) + " " + any(random, DEEDS) + " от скуки.", REACT, false);
                yield build(random, "", any(random, PET_LINES).replace("{pet}", any(random, pets)), REACT, false);
            }
            case 5 -> build(random, opener, any(random, COUPLE_LINES_LIKE).replace("{like}", any(random, COUPLE_LIKES)), COUPLE, false);
            default -> build(random, opener, any(random, COUPLE_LINES_MEMORY).replace("{memory}", any(random, COUPLE_MEMORIES)), COUPLE, false);
        };
    }

    private static AltukhaTalk.Topic generateEn(Random random, boolean couple, List<String> pets) {
        String opener = any(random, OPENERS_EN);
        int kind = random.nextInt(couple ? 7 : 5);
        return switch (kind) {
            case 0 -> build(random, opener, any(random, PROPOSALS_EN).replace("{act}", actEn(random)), YES_NO_EN, true);
            case 1 -> build(random, opener, any(random, PLACEMENTS_EN).replace("{item}", any(random, ITEM_EN)).replace("{place}", any(random, PLACES_EN)), YES_NO_EN, true);
            case 2 -> {
                String a = random.nextBoolean() ? any(random, FOOD_EN) : actEn(random);
                String b;
                do {
                    b = random.nextBoolean() ? any(random, FOOD_EN) : actEn(random);
                } while (b.equals(a));
                yield build(random, opener, any(random, CHOICES_EN).replace("{a}", a).replace("{b}", b), CHOICE_EN, true);
            }
            case 3 -> build(random, opener, "I " + any(random, DEEDS_EN) + " " + any(random, MOMENTS_EN) + ". " + any(random, SUFFIXES_EN), REACT_EN, true);
            case 4 -> {
                if (pets.isEmpty()) yield build(random, opener, "We need a pet. I " + any(random, DEEDS_EN) + " " + any(random, MOMENTS_EN) + " out of boredom.", REACT_EN, true);
                yield build(random, "", any(random, PET_LINES_EN).replace("{pet}", any(random, pets)), REACT_EN, true);
            }
            case 5 -> build(random, opener, any(random, COUPLE_LINES_LIKE_EN).replace("{like}", any(random, COUPLE_LIKES_EN)), COUPLE_EN, true);
            default -> build(random, opener, any(random, COUPLE_LINES_MEMORY_EN).replace("{memory}", any(random, COUPLE_MEMORIES_EN)), COUPLE_EN, true);
        };
    }

    private record Pools(List<String> warm, List<String> warmAnswers, List<String> joke, List<String> jokeAnswers, List<String> cold, List<String> coldAnswers) {
    }
}
