# Como contribuir com o JotMD

## Onde falar

Bugs e ideias: abra uma issue em <https://github.com/walterfr/JotMD/issues>. Para bugs, informe versão, sistema (Android ou Windows) e um `.md` mínimo que reproduza o problema (sem dados pessoais).

## Preparar o ambiente

- JDK 17
- Android SDK: `ANDROID_HOME` ou `local.properties` na raiz com `sdk.dir=/caminho/do/sdk`

```bash
./gradlew test                  # testes JVM de todos os módulos
./gradlew :app:assembleDebug    # APK debug
./gradlew :desktop:run --args="arquivo.md"
```

Sem `-PandroidOnly=true`, o `test` também compila o desktop. Com ele, o `:desktop` fica fora do build:

```bash
./gradlew test :app:assembleDebug -PandroidOnly=true
```

No PowerShell, use `.\gradlew.bat`. `:desktop:run` usa o mesmo `%APPDATA%\JotMD` do app instalado; para não misturar com as suas preferências e rascunhos:

```powershell
$env:APPDATA = "$env:TEMP\jotmd-dev"
.\gradlew.bat --no-daemon :desktop:run --args="arquivo.md"
```

## A regra que não se quebra

```
serialize(parse(texto)) == texto
```

Em palavras simples: **o app nunca reformata o arquivo da pessoa.** Ler um Markdown e gravá-lo de volta sem edições tem de produzir exatamente os mesmos bytes, inclusive espaços, linhas em branco, fim de linha e BOM. Se isso quebrar, arquivos são corrompidos em silêncio.

Quem vigia é o [`RoundtripTest`](core-md/src/test/kotlin/io/github/walterfr/jotmd/core/RoundtripTest.kt). Mexeu no parser ou no serializador, rode-o e acrescente o caso novo.

## Mudanças de código

- **Teste JVM antes** de mudar comportamento (`core-md/src/test`, `editor/src/test`). Bug corrigido deixa teste de regressão.
- Diff pequeno, reaproveitando o que existe; sem dependência nova para o que poucas linhas resolvem.
- Commits em [Conventional Commits](https://www.conventionalcommits.org/pt-br/), em pt-BR: `feat(editor): …`, `fix(app): …`. Código em inglês; comentários e documentação em pt-BR.
- `test` e `assembleDebug` passando antes de abrir o PR.

Decisões de arquitetura e armadilhas conhecidas estão em [`AGENTS.md`](AGENTS.md).
