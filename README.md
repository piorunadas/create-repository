# AutoMobHunter (Fabric, Minecraft 1.21.11)

## Budowanie (wymaga JDK 21 i Gradle 9.2+)
    gradle wrapper --gradle-version 9.2.1
    ./gradlew build          (Windows: gradlew.bat build)
Gotowy plik: build/libs/automobhunter-1.0.0.jar (nie ten z "-sources").
Test w grze bez instalacji: ./gradlew runClient

Bez lokalnego Gradle: wrzuć projekt na GitHub, zakładka Actions buduje jar.
IntelliJ IDEA: otwórz folder jako projekt Gradle, ustaw JDK 21.

## Instalacja
1. Zainstaluj Fabric Loader (0.18.1+) dla 1.21.11.
2. Do .minecraft/mods wrzuć Fabric API (dla 1.21.11) i jar moda.

## Użycie
J otwiera GUI, ESC zamyka (bot działa dalej). Konfiguracja: config/automobhunter.json.

## Ograniczenia
- Miecz, topór i jedzenie muszą być na pasku (sloty 1-9).
- Bot nie kopie, nie stawia bloków, nie otwiera drzwi i nie omija wszystkich zagrożeń.
- Jedzenie nie startuje, gdy otwarte jest GUI moda.
- Gra w tle: wyłącz pauzę po utracie fokusu (F3+P).
- Na serwerach takie boty są zwykle zabronione i grożą banem.
