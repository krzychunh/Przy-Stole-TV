# Przy Stole TV - Android / Google TV

**Remik 51, Tysiąc, Makao i Kanasta na Android TV i Google TV.** Telewizor pokazuje wspólny stół i wyniki, a każdy gracz trzyma swoje karty na ekranie telefonu. Żeby dołączyć, wystarczy zeskanować kod QR i otworzyć grę w przeglądarce na Androidzie lub iPhonie. Rozgrywka odbywa się w domowej sieci Wi-Fi.

W wersji **0.9.0** możesz grać z rodziną i znajomymi albo uzupełnić wolne miejsca botami. Animowany prowadzący 3D odczytuje zasady po polsku i wywołuje graczy po imieniu. W Remiku, Makao i Kanaście przy stole mogą zasiąść 2–4 osoby, a w Tysiącu grają trzy.

![Baner gry Przy Stole](app/src/main/res/drawable-nodpi/banner.png)

## Pierwsza gra

1. Zbuduj APK i zainstaluj go na telewizorze z Android TV 8 lub nowszym albo na przystawce z Google TV. Otwórz **Przy Stole**. [Instrukcja budowania APK](#projekt-android)
2. Wybierz na telewizorze **Remik**, **Tysiąc**, **Makao** lub **Kanastę**. Użyj strzałek i przycisku OK na pilocie.
3. Połącz telefony z domowym Wi-Fi. TV może korzystać także z kabla Ethernet do tego samego routera. Urządzenia muszą móc się ze sobą komunikować.
4. Każdy gracz skanuje kod QR z telewizora, otwiera stronę i wpisuje imię. Na iPhonie można użyć Aparatu i otworzyć link w Safari. Na Androidzie można użyć Chrome. Adres z portem i czterocyfrowy kod można też wpisać ręcznie.
5. Gdy gracze dołączą, na telewizorze wybierz **Rozdaj karty**. Kolej gracza i rozgrywane karty widać na TV. Prywatną rękę gracz ma na telefonie.

Internet nie jest potrzebny podczas gry. Jeżeli telefon nie otwiera strony, sprawdź połączenie z główną siecią domową. Sieć gościnna może blokować połączenia między urządzeniami.

## Prowadzący na telewizorze

Na nowym stole domyślnie towarzyszy Wam **Pik**. Podczas każdego rozdania po prawej stronie telewizora widać postać 3D. Odwraca się ku miejscu osoby na ruchu, gestykuluje na początku i na końcu rozdania, a podczas zapowiedzi porusza ustami. Prowadzący ma własne miejsce obok stołu. Na telefonach gracze nadal trzymają swoje karty.

Wybierz pilotem przycisk z imieniem prowadzącego na górnym pasku. Możesz obejrzeć i wybrać **Pik**, **Kier**, **Karo** lub **Trefl**, włączyć **Czytaj zasady** albo wybrać **Usuń prowadzącego**. Po usunięciu przycisk **Dodaj prowadzącego** pozwala przywrócić postać. Telewizor zapamiętuje wybór. Przy ograniczonych animacjach pokazuje postać w spokojnej pozie. Model, pozy na starsze urządzenia i grafika znajdują się w aplikacji.

Gdy trwa rozdanie, lektor najpierw podaje komunikat gry i imię osoby na ruchu, potem wraca do przerwanego zdania instrukcji. Odczyt działa również przed dołączeniem telefonów i korzysta z polskiego głosu offline telewizora.

## Gra z botami

Jeśli grasz sam, dołącz z telefonu i wybierz **Graj z botem** w Remiku, Makao lub Kanaście albo **Graj z 2 botami** w Tysiącu. Telewizor doda brakujących przeciwników i od razu rozda karty. Gdy w Tysiąca grają dwie osoby, **Graj z botem** uzupełni trzecie miejsce.

W poczekalni możesz też pilotem wybrać **Dodaj bota** po jednym na wolne miejsce. W Remiku, Makao i Kanaście przy jednym telefonie mogą usiąść od jednego do trzech botów. Aby usunąć bota przed rozpoczęciem meczu, wybierz na TV jego nazwę ze znakiem ×. Po ustawieniu składu wybierz **Rozdaj karty**.

Boty grają lokalnie na TV, korzystając z własnej ręki i informacji jawnych przy stole. Wykonują ruchy automatycznie i trafiają do tej samej tabeli wyników co gracze. Po wznowieniu zapisanego meczu TV podejmuje również przerwaną turę bota.

## Stół na telewizorze

Po rozdaniu każdy gracz ma stałe miejsce opisane numerem, położeniem i imieniem. Miejsce 1 jest na dole ekranu. Kolejne miejsca biegną zgodnie z ruchem wskazówek zegara. Każde stanowisko ma swój kolor i postać w kształcie koloru kart. Na telefonie widzisz tę samą postać co na TV. Jasna ramka i oznaczenie **Ruch** wskazują osobę, która teraz gra.

Podczas rozdania rewersy kart lecą do stanowisk. W Remiku widać, kto dobiera, wykłada układ lub odrzuca kartę. W Tysiącu po trzecim zagraniu karty zbierają się przy zwycięzcy lewy. Po rozdaniu spada konfetti. Urządzenie z włączonym ograniczeniem animacji pokazuje od razu kolejny stan stołu.

W każdej grze lektor na telewizorze zapowiada początek tury, np. „Krzysztof, twoja kolej”. Odczytuje imię lub nick wpisany przy dołączaniu, a przy turze bota jego nazwę. W Tysiącu zapowiada również gracza, który bierze lewę ostatnią zagraną kartą i rozpoczyna następną. Do odtwarzania zapowiedzi służy polski głos offline z ustawień syntezy mowy telewizora.

W Remiku po dobraniu karty ze stosu zakrytego lub ze stosu odrzutów jej turkusowa obwódka pulsuje na Twoim telefonie przez 5 sekund. Możesz w tym czasie zaznaczyć kartę albo posortować rękę. Jeśli w telefonie włączysz ograniczenie animacji, obwódka pozostanie przez ten sam czas nieruchoma.

W Remiku układy pojawiają się przy miejscu osoby, która je wyłożyła. Gdy ktoś inny dołoży kartę, jej znacznik **M2** oznacza na przykład gracza z miejsca 2. Wybierz układy danego gracza pilotem i naciśnij **OK**, aby obejrzeć wszystkie jego sekwensy i komplety w powiększeniu oraz sprawdzić, kto dołożył kartę. Układy, które leżały na stole już w momencie aktualizacji z 0.1.0 lub 0.2.0, pojawiają się w sekcji **Wspólne układy**. Dawny zapis nie identyfikuje osoby, która je wyłożyła.

W Tysiącu karta do lewy pojawia się przy miejscu zagrywającego. Po trzeciej karcie oznaczenie **Wzięta lewa** wskazuje zwycięzcę. Przycisk **Ostatnia lewa** pozwala ponownie obejrzeć karty w kolejności zagrania. Pośrodku stołu widać kontrakt, atut i odkryty musik w czasie rozdawania. Po zakończeniu rozdania ostatnie karty i wyniki pozostają widoczne do rozpoczęcia następnego rozdania.

## Warianty startowe

**Remik 51** obsługuje od 2 do 4 graczy. Używa dwóch talii i czterech jokerów. Gracie po 13 kart, a otwarcie wymaga co najmniej 51 punktów i jednego czystego sekwensu. Kilka układów można przygotować przyciskiem **Odłóż układ**, po czym zatwierdzić je razem. W każdym układzie może być jeden joker. Po otwarciu można go podmienić, użyć w kolejnym układzie lub dołożyć do kart na stole. Ostatnią kartę trzeba odrzucić. Przy tym stole można wziąć wierzchni odrzut również przed otwarciem, a joker pozostały na ręce kosztuje 25 pkt. Po pięciu rozdaniach wygrywa najniższa suma punktów karnych.

**Tysiąc** jest wariantem trzyosobowym. Zawiera licytację od 100, trzy karty w musiku, oddawanie po jednej karcie przeciwnikom, deklarację kontraktu, meldunki i osiem lew. Można meldować od pierwszej lewy. Obowiązuje dokładanie do koloru, obowiązek użycia atutu przy braku koloru i przebijanie, gdy jest możliwe. Od 800 pkt kolejne punkty gracz zdobywa jako rozgrywający. Gramy bez bomb. Po osiągnięciu 1000 pkt kończy się mecz. Jeżeli kilku graczy przekroczy lub osiągnie próg w tym samym rozdaniu, pierwszeństwo ma rozgrywający, o ile sam go osiągnął. W pozostałych przypadkach wygrywa najwyższa suma, a równe najwyższe wyniki oznaczają remis.

**Makao** obsługuje 2–4 graczy. Każdy dostaje pięć kart z talii 52 kart bez jokerów. Na stół trafia niefunkcyjna karta od piątki do dziesiątki albo król karo lub trefl. Wygrywasz rozdanie, gdy pozbędziesz się całej ręki. Trzy wygrane rozdania kończą mecz.

**Zagranie i dobranie.** Pierwsza karta musi pasować kolorem lub wartością do stołu. Do niej możesz zaznaczyć kolejne karty tej samej wartości. Kolejność zaznaczenia wyznacza kartę na wierzchu. Gdy nie masz ruchu, dobierasz jedną kartę. Jeśli pasuje, telefon od razu ją zaznacza. Możesz ją zagrać lub wybrać **Zachowaj kartę i zakończ turę**. Po przyjęciu kary za atak tura kończy się od razu. Zużyte odrzuty wracają do puli po przetasowaniu, a wierzchnia karta zostaje na stole.

**Śpisz i odbicie.** Jedna czwórka oznacza jedną opuszczoną własną kolejkę. Jeśli masz czwórkę, możesz dołożyć jedną lub kilka, aby przekazać sumę dalej, albo wybrać **Śpię**. Jeśli nie masz czwórki, stół automatycznie przypisuje całą karę i przekazuje kolej dalej. Po jednej usłyszysz „Śpisz tę kolejkę”, a po trzech „Śpisz przez trzy kolejki”. Bieżąca kolejka jest pierwszą pominiętą. Dalsze postoje są liczone przy kolejnych obiegach. Podczas snu liczba kart na ręce się nie zmienia.

**Żądania i ataki.** As żąda koloru, kolejny as może go zmienić. Waletem możesz zażądać wartości od 5 do 10 albo króla karo lub trefl. Żądanie wartości obowiązuje przez pełny obieg, łącznie z następną turą żądającego. Możesz też wybrać **Brak żądania**. Jeśli trwało wcześniejsze żądanie, ten wybór je odwołuje. Kolejna osoba dokłada kartę według zwykłych zasad. Lektor ogłasza zagranie bez żądania, odwołanie lub zmianę żądania. Dwójkę przebijasz inną dwójką lub trójką w tym samym kolorze, trójkę inną trójką lub dwójką w tym samym kolorze. Każda zagrana dwójka lub trójka dodaje swoją wartość do kary. Król kier daje pięć kart następnemu, a król pik poprzedniemu graczowi. Podczas obrony przed królem można dołożyć jednego lub kilka królów bojowych. Kierunek wyznacza ostatni bojowy król w grupie. Króle karo i trefl są zwykłe. W zwykłym ruchu obowiązuje „dama na wszystko, wszystko na damę”. Przy aktywnym żądaniu, ataku lub uśpieniu trzeba odpowiedzieć na dany efekt.

**Makao, Stop Makao i zakończenie.** Jeśli po zagraniu zostaje Ci jedna karta, wybierz **Makao!**. Lektor wypowie hasło, a innym osobom nie pojawi się przycisk zgłoszenia. Po zagraniu bez zapowiedzi każdy inny uczestnik może zgłosić **Stop Makao!** przed następnym zaakceptowanym ruchem. Pierwsze zgłoszenie daje pięć kart, w razie potrzeby z dodatkowej talii. Automatyczne pominięcie śpiącego gracza jest częścią zagrania czwórki. Jeśli ruch od razu wróci do osoby zgłaszanej, gra daje pozostałym co najmniej trzy sekundy na reakcję. Gdy zagrywasz ostatnią kartę lub całą grupę, wybierz **Po makale!**. Hasło wypowiada telewizor. Można skończyć kartą funkcyjną. Ostatni as lub walet zamyka rozdanie bez nowego żądania.

**Kanasta** jest grą do 5000 pkt, dwiema taliami z czterema jokerami. Dwie osoby dostają po 15 kart i potrzebują dwóch kanast do zamknięcia. Trzy osoby grają indywidualnie, dostają po 13 kart i potrzebują jednej kanasty. W obu wariantach dobiera się po dwie karty. Przy czterech osobach pary z miejsc 1 i 3 oraz 2 i 4 mają wspólne układy i punktację. Każdy dostaje 11 kart, dobiera jedną i potrzebuje jednej kanasty swojej pary.

Wykładaj co najmniej trzy karty jednej wartości, w tym przynajmniej dwie naturalne. Dwójki i jokery są zastępcze, najwyżej trzy na układ. Przy siedmiu kartach układ staje się kanastą. Próg pierwszego wyłożenia zależy od dotychczasowego wyniku i wynosi 15, 50, 90 lub 120 pkt. Kilka układów przygotuj przez **Odłóż układ**. Przy dobieraniu ze stosu odkrytego telefon pokaże karty potrzebne do wyłożenia wierzchu. Do otwarcia możesz dołożyć własne układy w tym samym ruchu, zanim reszta stosu trafi do ręki.

Czysta kanasta daje 500 pkt, mieszana 300. Czerwone trójki są automatycznie wykładane i zastępowane przy dobieraniu z puli. Zamknięcie daje 100 pkt lub 200 za zamknięcie z ręki z własną kanastą. Punktacja obejmuje wyłożone karty, czerwone trójki i karty pozostałe na rękach. Na telewizorze wybierz układy gracza lub pary, aby je powiększyć. Przycisk **Zasady** opisuje też zamrożenie stosu i czarne trójki.

## Porównanie zasad

- **Makao.** Sumowanie czwórek i odbicie kolejną czwórką opisują [zasady Dzień Dobry TVN](https://dziendobry.tvn.pl/styl-zycia/jak-grac-w-makao-zasady-sposoby-na-zwyciestwo-st9239904). Czas działania asa i waleta odpowiada [opisowi wariantu](https://pasjans-online.pl/zasady/makao). Przy tym stole samodzielna zapowiedź chroni przed karą pięciu kart, a mecz trwa do trzech wygranych rozdań.
- **Remik 51.** Próg 51 pkt i czysty sekwens są zgodne z [polskim opisem Remika](https://www.empik.com/pasje/remik-zasady-gry,135028,a). W naszej grze odrzut można wziąć również przed otwarciem, obowiązuje jeden joker na układ i pięć rozdań.
- **Tysiąc.** Licytacja, wartość meldunków, przebijanie, próg 800 oraz rozstrzygnięcie jednoczesnego osiągnięcia 1000 pkt opierają się na [zasadach Kurnika](https://www.kurnik.pl/tysiac/zasady.phtml). Ten stół rozgrywa wszystkie rozdania bez bomb.
- **Kanasta.** Otwarcie, zamrożenie stosu, punktację i zasady gry w dwie osoby oraz w cztery osoby w parach porównano z [opisem klasycznej Kanasty w Pagat](https://www.pagat.com/rummy/canasta.html). Przy trzech osobach nasz stół używa wariantu indywidualnego do 5000 pkt. Opisany tam wariant trzyosobowy przewiduje tymczasowy sojusz i 7500 pkt.

## Wyniki i powrót do gry

- Po pierwszym ukończonym rozdaniu przycisk **Wyniki** na TV pokazuje podium, punkty i historię rozdań. Remisy dają graczom to samo miejsce. Na koniec meczu podium można otworzyć również przyciskiem **Pokaż podium**.
- TV zapisuje grę lokalnie po zaakceptowaniu ruchu. Po ponownym otwarciu aplikacji można kontynuować to samo rozdanie.
- Telefon zapamiętuje miejsce w przeglądarce. Po odświeżeniu lub zablokowaniu telefonu wróć na ten sam adres w tej samej przeglądarce i profilu. Do odzyskania miejsca potrzebne są zachowane dane strony.
- W trakcie gry kod QR i adres można ponownie wyświetlić na TV w menu **Stół**.
- **Otwórz nowy stół** zamyka bieżące rozdanie i nadaje nowy kod. Wyniki ukończonych rozdań trafiają do historii na TV. Aplikacja przechowuje do 30 takich stołów.

## Projekt Android

Kod aplikacji i serwera znajduje się w katalogu `app/src/main/java/pl/przystole/tv`. Interfejs telefonu i TV oraz generator QR są w `app/src/main/assets/web`. Zasoby są dołączone do APK. Pliki licencji fontów i generatora QR znajdują się w `app/src/main/assets/licencje`.

Projekt można otworzyć w Android Studio lub zbudować z zainstalowanymi JDK 17, Gradle 8.11.1 i Android SDK Platform 36. Polecenie w katalogu zawierającym `settings.gradle` jest następujące.

```powershell
gradle :app:assembleDebug
```

Własny APK znajdziesz w `app/build/outputs/apk/debug/app-debug.apk`. Gradle podpisuje tę wersję lokalnym kluczem debug.

Katalog `sprawdzenie` zawiera testy reguł i pomocniczy serwer JVM korzystający z tego samego kodu i zasobów co aplikacja na TV.
