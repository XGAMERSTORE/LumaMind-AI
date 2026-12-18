# LumaMind AI

Soukromý hybridní AI asistent pro Android. Cílem projektu je osobní AI pracovní prostor pro chat, programování, tvorbu aplikací, práci s dokumenty, analýzu obrázků a webové nástroje.

## Aktuální základ
- Nativní Android aplikace v Kotlinu.
- Tmavé rozhraní v češtině.
- Knihovna dokumentů a lokální OCR přes ML Kit.
- AI chat s lokálním Ollama serverem.
- Volitelný online endpoint kompatibilní s OpenAI Chat Completions.
- Lokální historie chatu a nastavení.
- GitHub Actions sestavuje debug APK a ukládá ho jako artifact.

## Hybridní AI
V aplikaci otevři **AI Chat → Nastavení**:
1. Lokální Ollama URL (např. `http://192.168.1.20:11434`).
2. Název lokálního modelu (např. `qwen2.5:14b`).
3. Volitelně online endpoint, model a API klíč.

Aplikace zkusí nejprve lokální Ollama server. Pokud není dostupný a online endpoint je nakonfigurován, použije online AI.

### Ollama na počítači
- Nainstaluj Ollama a stáhni model, například `ollama pull qwen2.5:14b`.
- Pro přístup z telefonu nastav Ollama server tak, aby naslouchal i v lokální síti (např. `OLLAMA_HOST=0.0.0.0:11434`).
- Povol port 11434 ve firewallu pouze pro důvěryhodnou domácí síť.
- V telefonu nastav lokální IP adresu počítače. Telefon a PC musí být ve stejné síti.
- Nepublikuj Ollama port přímo do internetu.

## Build APK
GitHub Actions se spustí při každém pushi do `main` nebo ručně přes Actions → Build Android APK → Run workflow. Po dokončení otevři běh workflow a stáhni artifact **LumaMind-AI-debug**. APK je debug build určený pro instalaci a testování.

## Plán dalšího vývoje
1. Přílohy: PDF, DOCX, TXT, XLSX a obrázky přímo v chatu.
2. Analýza dokumentů a obrázků přes vision modely.
3. Nástroje pro generování projektů, úpravu souborů a sestavování APK.
4. Webové vyhledávání a citace zdrojů.
5. Soukromá, editovatelná paměť uložená lokálně.
6. Bezpečné řízení nástrojů a potvrzení před rizikovými akcemi.

## Bezpečnost a soukromí
- Do veřejného repozitáře nevkládej API klíče, hesla ani soukromé osobní poznámky.
- Online API klíč je zatím uložen lokálně v soukromých preferencích aplikace; pro produkční vydání je vhodné doplnit Android Keystore.
- Aplikace zatím neposkytuje plnou schopnost autonomně vytvářet a instalovat aplikace. To je další vývojová fáze.
