package ru.recoin.implement.screens.mainmenu;

import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static ru.recoin.implement.screens.menu.MenuKit.tr;

final class AltukhaTalk {
    static final List<String> AMBIENT = List.of(
            "Уютно тут у тебя",
            "Может, купим ещё растений?",
            "Кто опять раскидал мячики?",
            "Я бы сейчас чего-нибудь поела",
            "Эта стена просит картину",
            "Включи что-нибудь послушать");
    private static final List<String> AMBIENT_EN = List.of(
            "It's cozy in here",
            "Maybe we should buy more plants?",
            "Who scattered the balls again?",
            "I could really eat something right now",
            "This wall is begging for a painting",
            "Put on some music");
    static final List<String> COOKING = List.of("Подай соль!", "Пахнет отлично", "Только не сожги", "Питомцы уже сбежались");
    private static final List<String> COOKING_EN = List.of("Pass the salt!", "Smells great", "Just don't burn it", "The pets are already gathering");
    static final List<String> MUSIC = List.of("Обожаю этот трек", "Сделай погромче!", "Давай следующую потом", "Вот это басы");
    private static final List<String> MUSIC_EN = List.of("I love this track", "Turn it up!", "Next one after this", "What a bassline");
    static final List<String> MOVIE = List.of("Смотри, смотри!", "Я так и знала", "Сейчас будет лучший момент", "Кто это вообще?");
    private static final List<String> MOVIE_EN = List.of("Look, look!", "I knew it", "Here comes the best part", "Who even is that?");
    static final List<String> COUPLE_AMBIENT = List.of(
            "Иди сюда, соскучилась",
            "Давай сегодня поужинаем вместе",
            "Мне нравится наш дом",
            "Ты сегодня какой-то красивый",
            "Посидим вечером вдвоём?",
            "Не забудь покормить питомцев, милый");
    private static final List<String> COUPLE_AMBIENT_EN = List.of(
            "Come here, I missed you",
            "Let's have dinner together tonight",
            "I love our home",
            "You look extra handsome today",
            "Want to hang out together tonight?",
            "Don't forget to feed the pets, sweetheart");
    static final List<String> DATE = List.of("Хорошо тут с тобой", "Расскажи что-нибудь", "Давай почаще так", "Я рада, что мы вместе");
    private static final List<String> DATE_EN = List.of("It's so nice here with you", "Tell me something", "Let's do this more often", "I'm glad we're together");
    static final List<String> PLAY = List.of("Лови!", "Смотри, как радуется", "Кто тут хороший?", "Ещё разок!");
    private static final List<String> PLAY_EN = List.of("Catch!", "Look how happy they are", "Who's a good pet?", "One more time!");

    private static final List<Topic> TOPICS = List.of(
            new Topic("Мне двадцать три, а я до сих пор не умею нормально варить суп.", List.of(
                    new Reply("Научимся вместе", "Договорились. Но солишь ты.", 2),
                    new Reply("Суп переоценён", "Вот это позиция.", 1),
                    new Reply("Да, это грустно", "Спасибо за поддержку.", -1))),
            new Topic("Какой питомец тебе нравится больше всех?", List.of(
                    new Reply("Все одинаково", "Дипломат.", 1),
                    new Reply("Тот, что сейчас рядом", "Он это запомнит.", 2),
                    new Reply("Кот из меню", "Он вообще не наш, он сам пришёл.", 1))),
            new Topic("Ты бы переехал куда-нибудь из этого дома?", List.of(
                    new Reply("Нет, тут всё моё", "Понимаю. Я тоже привыкла.", 2),
                    new Reply("Только на этаж выше", "Запишу в планы ремонта.", 1),
                    new Reply("Хоть завтра", "А я? А питомцы?", -1))),
            new Topic("Я сегодня полдня смотрела в окно. Там опять дождь.", List.of(
                    new Reply("Люблю такую погоду", "И я. Под неё хорошо спится.", 2),
                    new Reply("Поменяем вид на космос", "Так можно было?", 1),
                    new Reply("Займись чем-нибудь", "Вот спасибо.", -1))),
            new Topic("Зачем тебе столько сундуков?", List.of(
                    new Reply("На всякий случай", "Классический ответ хомяка.", 1),
                    new Reply("Там сюрприз", "Ненавижу сюрпризы. Показывай.", 2),
                    new Reply("Не задавай вопросов", "Теперь я точно посмотрю.", 0))),
            new Topic("Какой твой самый глупый проигрыш?", List.of(
                    new Reply("Поставил всё на ракетку", "И она взорвалась сразу?", 1),
                    new Reply("Упал с лестницы в бою", "Я это себе представила. Спасибо.", 2),
                    new Reply("Я не проигрываю", "Конечно-конечно.", 0))),
            new Topic("Если бы у дома было имя, как бы ты его назвал?", List.of(
                    new Reply("Берлога", "Подходит. Тут вечно бардак.", 2),
                    new Reply("Штаб", "Штаб чего? Мисок?", 1),
                    new Reply("Дом и дом", "Какой же ты романтик.", 0))),
            new Topic("Я переставила кресло, а ты даже не заметил.", List.of(
                    new Reply("Заметил, так лучше", "Врёшь, но приятно.", 2),
                    new Reply("Прости, поставлю как ты хочешь", "Ладно, прощён.", 1),
                    new Reply("Какое кресло?", "Всё, разговор окончен.", -1))),
            new Topic("Что бы ты приготовил, если бы умел всё?", List.of(
                    new Reply("Пиццу", "Хороший выбор, без споров.", 2),
                    new Reply("Золотое яблоко", "Это не еда, это налог.", 1),
                    new Reply("Заказал бы", "И зачем я спрашиваю.", 0))),
            new Topic("Тебе не кажется, что нам нужно больше света?", List.of(
                    new Reply("Купим торшер", "Да! Тёплый такой.", 2),
                    new Reply("Камин же есть", "Камин не для чтения.", 1),
                    new Reply("Мне и так видно", "Ты живёшь как крот.", 0))),
            new Topic("Как думаешь, питомцы понимают, что мы про них говорим?", List.of(
                    new Reply("Конечно, смотри на него", "Теперь мне неловко.", 2),
                    new Reply("Только про еду", "Звучит правдоподобно.", 1),
                    new Reply("Нет", "Он на тебя обиделся.", 0))),
            new Topic("Чем займёмся, когда надоест всё это?", List.of(
                    new Reply("Достроим ещё этаж", "Ты неисправим.", 2),
                    new Reply("Съездим куда-нибудь", "Ловлю на слове.", 2),
                    new Reply("Мне не надоест", "Завидую.", 1))),
            new Topic("Ты вообще спишь? Я видела, как ты в три ночи на аукционе сидел.", List.of(
                    new Reply("Там лучшие цены ночью", "Логично. Но поспать всё равно надо.", 2),
                    new Reply("Не твоё дело", "Ладно-ладно, не кипятись.", -1),
                    new Reply("Сплю, когда рулетка закончится", "То есть никогда.", 1))),
            new Topic("Какая у нас комната самая удачная, как думаешь?", List.of(
                    new Reply("Та, где камин", "Согласна. Там лучше всего вечером.", 2),
                    new Reply("Та, где ты сидишь", "Подлиза.", 2),
                    new Reply("Все так себе", "Эй, я тут вообще-то помогала.", -1))),
            new Topic("Если бы питомцы умели говорить, что бы они сказали?", List.of(
                    new Reply("Покорми меня", "Точно. Первым делом.", 2),
                    new Reply("Хватит меня гладить", "Вот уж нет, им нравится.", 1),
                    new Reply("Ничего, они глупые", "Не говори так при них!", -2))),
            new Topic("Какую музыку ты слушаешь, когда играешь?", List.of(
                    new Reply("Фонк", "Ну конечно, фонк.", 1),
                    new Reply("Пигстеп на повторе", "Вкус есть, уважаю.", 2),
                    new Reply("Ничего, только звуки ударов", "Жутковато, но ладно.", 0))),
            new Topic("У меня тут идея: перекрасить стены. Что скажешь?", List.of(
                    new Reply("Давай в пурпур", "Смело. Мне нравится.", 2),
                    new Reply("Выбирай сама", "Вот теперь ты мне нравишься как сосед.", 2),
                    new Reply("Стены и так нормальные", "Скучный ты.", -1))),
            new Topic("Ты когда-нибудь выбивал что-то редкое с первого раза?", List.of(
                    new Reply("Было один раз", "Везунчик. Покажешь в рамке?", 2),
                    new Reply("Ни разу, всё через боль", "Знакомо. Держись.", 1),
                    new Reply("Конечно, я всегда выбиваю", "Ага, а коины где?", 0))),
            new Topic("Что будем делать вечером?", List.of(
                    new Reply("Приготовим что-нибудь", "Я за. Только плита нужна.", 2),
                    new Reply("Посмотрим телек", "Договорились, попкорн твой.", 2),
                    new Reply("Я занят", "Ну и ладно, поиграю с питомцами.", -1))),
            new Topic("Спасибо, что пустил пожить. Тут правда классно.", List.of(
                    new Reply("Живи сколько хочешь", "Спасибо. Это много значит.", 3),
                    new Reply("За аренду потом поговорим", "Ха-ха. Очень смешно.", 0),
                    new Reply("Только не трогай мой сундук", "Поздно.", 1))));

    private static final List<Topic> COUPLE_TOPICS = List.of(
            new Topic("Помнишь, как я сюда только въехала? Ты был таким серьёзным.", List.of(
                    new Reply("Я стеснялся", "Ну да, конечно. Но это мило.", 3),
                    new Reply("Я и сейчас серьёзный", "Особенно когда гладишь питомцев.", 1),
                    new Reply("Не помню", "Вот так всегда.", -1))),
            new Topic("Давай в выходной никуда не пойдём и просто будем дома?", List.of(
                    new Reply("Идеальный план", "Тогда я на кухню, а ты за пледом.", 3),
                    new Reply("Только если приготовишь", "Вместе приготовим.", 2),
                    new Reply("У меня аукцион", "Опять?", -1))),
            new Topic("Мне нравится, как ты разговариваешь с питомцами, когда думаешь, что я не слышу.", List.of(
                    new Reply("Ты всё слышала?!", "Всё. Особенно про лучшего мальчика.", 3),
                    new Reply("Это деловые разговоры", "Конечно, деловые.", 2),
                    new Reply("Я так не делаю", "Делаешь.", 0))),
            new Topic("Какой у нас будет следующий этаж?", List.of(
                    new Reply("Какой захочешь", "Осторожно, я разорю тебя на ковры.", 3),
                    new Reply("С большим окном", "И чтобы вид на закат.", 2),
                    new Reply("Хватит этажей", "Скучно с тобой. Шучу.", 0))),
            new Topic("Спасибо за сегодняшний вечер.", List.of(
                    new Reply("Тебе спасибо", "Обними меня потом.", 3),
                    new Reply("Повторим завтра", "Я запомню.", 2),
                    new Reply("А что было?", "Ты издеваешься?", -2))),
            new Topic("Знаешь, мне с тобой спокойно. Даже когда ты весь день в рулетке.", List.of(
                    new Reply("Мне с тобой тоже", "Вот и хорошо.", 2),
                    new Reply("Сейчас, ещё один прокрут", "Я всё вижу.", 0),
                    new Reply("Брошу рулетку ради тебя", "Не ври, но приятно.", 1))),
            new Topic("Сходим вечером посмотреть на закат? Хотя бы из окна.", List.of(
                    new Reply("Конечно, пойдём", "Тогда я заварю чай.", 2),
                    new Reply("Купим окно получше", "Романтик года.", 1),
                    new Reply("Давай завтра", "Ты так и вчера говорил.", -1))),
            new Topic("Что тебе во мне нравится больше всего?", List.of(
                    new Reply("Как ты смеёшься", "Ну хватит, я краснею.", 3),
                    new Reply("Что ты кормишь питомцев", "Хоть кто-то их кормит.", 1),
                    new Reply("Сложный вопрос", "Неправильный ответ!", -1))));

    private static final List<Topic> TOPICS_EN = List.of(
            new Topic("I'm twenty-three and I still can't make a proper soup.", List.of(
                    new Reply("We'll learn together", "Deal. But you handle the salt.", 2),
                    new Reply("Soup is overrated", "Now that's a stance.", 1),
                    new Reply("Yeah, that's sad", "Thanks for the support.", -1))),
            new Topic("Which pet do you like the most?", List.of(
                    new Reply("All of them equally", "Diplomat.", 1),
                    new Reply("Whichever is closest right now", "They'll remember that.", 2),
                    new Reply("The menu cat", "He's not even ours, he just showed up.", 1))),
            new Topic("Would you ever move out of this house?", List.of(
                    new Reply("No, everything I have is here", "I get it. I'm used to it too.", 2),
                    new Reply("Only to a higher floor", "Adding that to the renovation plan.", 1),
                    new Reply("Even tomorrow", "What about me? And the pets?", -1))),
            new Topic("I spent half the day staring out the window. It's raining again.", List.of(
                    new Reply("I love this weather", "Me too. Great for sleeping.", 2),
                    new Reply("Let's switch the view to space", "We could do that?!", 1),
                    new Reply("Go find something to do", "Well, thanks.", -1))),
            new Topic("Why do you have so many chests?", List.of(
                    new Reply("Just in case", "Classic hoarder answer.", 1),
                    new Reply("There's a surprise inside", "I hate surprises. Show me.", 2),
                    new Reply("Don't ask questions", "Now I'm definitely looking.", 0))),
            new Topic("What was your dumbest loss?", List.of(
                    new Reply("Bet everything on the rocket", "And it exploded right away?", 1),
                    new Reply("Fell off a ladder in a fight", "I just pictured that. Thanks.", 2),
                    new Reply("I don't lose", "Sure, sure.", 0))),
            new Topic("If this house had a name, what would you call it?", List.of(
                    new Reply("The Den", "Fits. It's always a mess in here.", 2),
                    new Reply("Headquarters", "HQ of what? Food bowls?", 1),
                    new Reply("Just a house", "What a romantic you are.", 0))),
            new Topic("I moved the armchair and you didn't even notice.", List.of(
                    new Reply("I noticed, it's better now", "You're lying, but it's sweet.", 2),
                    new Reply("Sorry, I'll put it how you like", "Fine, forgiven.", 1),
                    new Reply("What armchair?", "That's it, conversation over.", -1))),
            new Topic("What would you cook if you could cook anything?", List.of(
                    new Reply("Pizza", "Solid choice, no arguments.", 2),
                    new Reply("A golden apple", "That's not food, that's a tax.", 1),
                    new Reply("I'd order takeout", "Why do I even ask.", 0))),
            new Topic("Don't you think we need more light in here?", List.of(
                    new Reply("Let's buy a floor lamp", "Yes! A warm one.", 2),
                    new Reply("We have a fireplace", "You can't read by a fireplace.", 1),
                    new Reply("I can see just fine", "You live like a mole.", 0))),
            new Topic("Do you think the pets understand when we talk about them?", List.of(
                    new Reply("Of course, look at them", "Now I feel awkward.", 2),
                    new Reply("Only when it's about food", "Sounds believable.", 1),
                    new Reply("No", "You just offended them.", 0))),
            new Topic("What will we do when we get tired of all this?", List.of(
                    new Reply("Build another floor", "You're hopeless.", 2),
                    new Reply("Go on a trip somewhere", "I'm holding you to that.", 2),
                    new Reply("I'll never get tired", "I envy you.", 1))),
            new Topic("Do you ever sleep? I saw you on the auction house at 3 AM.", List.of(
                    new Reply("Best prices are at night", "Fair. You still need sleep though.", 2),
                    new Reply("None of your business", "Alright, alright, don't get mad.", -1),
                    new Reply("I'll sleep when roulette ends", "So never.", 1))),
            new Topic("Which room of ours turned out best, do you think?", List.of(
                    new Reply("The one with the fireplace", "Agreed. Best spot in the evening.", 2),
                    new Reply("Whichever one you're in", "Flatterer.", 2),
                    new Reply("They're all meh", "Hey, I helped decorate here!", -1))),
            new Topic("If the pets could talk, what would they say?", List.of(
                    new Reply("Feed me", "Definitely. First thing.", 2),
                    new Reply("Stop petting me", "No way, they love it.", 1),
                    new Reply("Nothing, they're dumb", "Don't say that in front of them!", -2))),
            new Topic("What music do you listen to while playing?", List.of(
                    new Reply("Phonk", "Of course it's phonk.", 1),
                    new Reply("Pigstep on repeat", "Good taste, respect.", 2),
                    new Reply("Nothing, just hit sounds", "A bit creepy, but okay.", 0))),
            new Topic("I have an idea: repaint the walls. What do you say?", List.of(
                    new Reply("Let's go with purpur", "Bold. I like it.", 2),
                    new Reply("You pick", "Now I really like you as a roommate.", 2),
                    new Reply("The walls are fine as is", "You're boring.", -1))),
            new Topic("Have you ever pulled something rare on the first try?", List.of(
                    new Reply("Happened once", "Lucky. Gonna hang it in a frame?", 2),
                    new Reply("Never, only pain", "Relatable. Hang in there.", 1),
                    new Reply("Of course, I always hit", "Right, so where are the coins?", 0))),
            new Topic("What are we doing tonight?", List.of(
                    new Reply("Let's cook something", "I'm in. Just need a furnace.", 2),
                    new Reply("Watch TV", "Deal, popcorn's on you.", 2),
                    new Reply("I'm busy", "Fine, I'll play with the pets then.", -1))),
            new Topic("Thanks for letting me stay here. It's really nice.", List.of(
                    new Reply("Stay as long as you want", "Thank you. That means a lot.", 3),
                    new Reply("We'll talk rent later", "Haha. Very funny.", 0),
                    new Reply("Just don't touch my chest", "Too late.", 1))));

    private static final List<Topic> COUPLE_TOPICS_EN = List.of(
            new Topic("Remember when I first moved in? You were so serious.", List.of(
                    new Reply("I was shy", "Sure, sure. That's cute though.", 3),
                    new Reply("I'm still serious", "Especially when you pet the animals.", 1),
                    new Reply("I don't remember", "Typical.", -1))),
            new Topic("Let's not go anywhere this weekend and just stay home?", List.of(
                    new Reply("Perfect plan", "I'll take the kitchen, you grab a blanket.", 3),
                    new Reply("Only if you cook", "We'll cook together.", 2),
                    new Reply("I have auctions to check", "Again?", -1))),
            new Topic("I love how you talk to the pets when you think I can't hear.", List.of(
                    new Reply("You heard all of that?!", "Every word. Especially 'best boy'.", 3),
                    new Reply("Those are business talks", "Of course, pure business.", 2),
                    new Reply("I don't do that", "You totally do.", 0))),
            new Topic("What should our next floor be like?", List.of(
                    new Reply("Whatever you want", "Careful, I'll bankrupt you on rugs.", 3),
                    new Reply("With a huge window", "And a sunset view.", 2),
                    new Reply("Enough floors", "You're no fun. Kidding.", 0))),
            new Topic("Thanks for tonight.", List.of(
                    new Reply("Thank you too", "Hug me later.", 3),
                    new Reply("Let's do it again tomorrow", "I'll remember that.", 2),
                    new Reply("Wait, what happened?", "Are you kidding me?", -2))),
            new Topic("You know, I feel at ease with you. Even when you spin roulette all day.", List.of(
                    new Reply("Same with you", "Good.", 2),
                    new Reply("Just one more spin", "I see everything.", 0),
                    new Reply("I'll quit roulette for you", "Don't lie, but that's sweet.", 1))),
            new Topic("Want to watch the sunset tonight? Even if it's from the window.", List.of(
                    new Reply("Of course, let's go", "I'll make some tea then.", 2),
                    new Reply("Let's buy a better window", "Romantic of the year.", 1),
                    new Reply("Maybe tomorrow", "You said that yesterday too.", -1))),
            new Topic("What do you like most about me?", List.of(
                    new Reply("The way you laugh", "Stop it, I'm blushing.", 3),
                    new Reply("That you feed the pets", "At least someone feeds them.", 1),
                    new Reply("Tough question", "Wrong answer!", -1))));

    private AltukhaTalk() {
    }

    static List<String> ambient() {
        return MenuDescriptionLocalizer.isRussian() ? AMBIENT : AMBIENT_EN;
    }

    static List<String> cooking() {
        return MenuDescriptionLocalizer.isRussian() ? COOKING : COOKING_EN;
    }

    static List<String> music() {
        return MenuDescriptionLocalizer.isRussian() ? MUSIC : MUSIC_EN;
    }

    static List<String> movie() {
        return MenuDescriptionLocalizer.isRussian() ? MOVIE : MOVIE_EN;
    }

    static List<String> coupleAmbient() {
        return MenuDescriptionLocalizer.isRussian() ? COUPLE_AMBIENT : COUPLE_AMBIENT_EN;
    }

    static List<String> date() {
        return MenuDescriptionLocalizer.isRussian() ? DATE : DATE_EN;
    }

    static List<String> play() {
        return MenuDescriptionLocalizer.isRussian() ? PLAY : PLAY_EN;
    }

    static Topic next(Random random, boolean couple, List<String> pets, Set<String> seen) {
        boolean russian = MenuDescriptionLocalizer.isRussian();
        List<Topic> primary = russian ? TOPICS : TOPICS_EN;
        List<Topic> romantic = russian ? COUPLE_TOPICS : COUPLE_TOPICS_EN;
        List<Topic> fresh = new ArrayList<>();
        for (Topic topic : primary) if (!seen.contains(topic.line())) fresh.add(topic);
        if (couple) for (Topic topic : romantic) if (!seen.contains(topic.line())) fresh.add(topic);
        Topic topic = null;
        if (russian) {
            if (!fresh.isEmpty() && random.nextInt(3) == 0) topic = fresh.get(random.nextInt(fresh.size()));
            for (int attempt = 0; topic == null && attempt < 2000; attempt++) {
                Topic candidate = AltukhaTalkGenerator.generate(random, couple, pets);
                if (!seen.contains(candidate.line())) topic = candidate;
            }
            if (topic == null) topic = fresh.isEmpty() ? AltukhaTalkGenerator.generate(random, couple, pets) : fresh.getFirst();
        } else {
            if (!fresh.isEmpty()) {
                topic = fresh.get(random.nextInt(fresh.size()));
            } else {
                List<Topic> all = new ArrayList<>(primary);
                if (couple) all.addAll(romantic);
                topic = all.get(random.nextInt(all.size()));
            }
        }
        seen.add(topic.line());
        return topic;
    }

    static String level(int bond, boolean couple) {
        if (couple) return tr("Пара", "Couple");
        return level(bond);
    }

    static String level(int bond) {
        if (bond >= 80) return tr("Лучшие друзья", "Best friends");
        if (bond >= 50) return tr("Друзья", "Friends");
        if (bond >= 20) return tr("Приятели", "Pals");
        return tr("Знакомые", "Acquaintances");
    }

    record Reply(String text, String answer, int bond) {
    }

    record Topic(String line, List<Reply> replies) {
    }
}
