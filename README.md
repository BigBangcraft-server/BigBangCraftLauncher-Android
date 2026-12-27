# BigBangCraft Launcher • Android

![Porto de BigMonCraft](app_pojavlauncher/src/main/res/drawable-nodpi/bbc_porto.webp)

**Além das Ruínas** · Minecraft Java 1.21.1 · Fabric Loader 0.20.1 · BigMonCraft 1.0.15

Prévia de desenvolvimento para celulares Android ARM64. A tela de início usa a arte do Porto, o símbolo e as cores do [launcher de PC](https://github.com/BigBangcraft-server/BigBangCraftLauncher). O APK de laboratório ainda depende de validação em aparelho real. Não há versão estável.

## Como funciona

1. Entre com uma conta Microsoft com direito ao Minecraft Java. Contas locais ou de demonstração não iniciam o jogo.
2. **Instalar** consulta o [manifesto do servidor](https://bigbangcraft.com.br/launcher/pack/distribution.json), confere a revisão aprovada e baixa os arquivos de cada origem. O APK não contém o jogo ou o modpack.
3. **Jogar BigMonCraft** confere a instalação, preserva configurações mutáveis e seleciona o perfil. Os controles incluem Lançar, Equipe e setas.
4. **Atualizar** e **Reparar arquivos** conferem todos os 550 arquivos. Uma pasta separada recebe o conteúdo, com conferência de tamanho e SHA-256. A revisão atual só aceita o manifesto fixado no código. Uma nova versão do canal exige revisão e atualização do hash. O perfil anterior fica disponível para revalidação quando compatível.

## Antes do primeiro teste

- Android 10 ou superior, sistema de 64 bits ARM, páginas de 4 KiB. Confira com `adb shell getconf PAGE_SIZE` (4096). Há bibliotecas nativas ainda sem alinhamento para 16 KiB.
- Sugerimos 8 GB de RAM e 6 GB livres para o ensaio. Há 92 mods, incluindo Cobblemon 1.8.4 e os recursos CCC. O Sodium pode apresentar falhas gráficas. Áudio, consumo de memória e reconexão aguardam validação.
- Teste em aparelho secundário. Não compartilhe tokens, senhas, capturas de login ou logs completos. O aplicativo de desenvolvimento é depurável. O runtime móvel Java 21.0.1 tem digest fixado e requer atualização antes da distribuição estável. O cliente OAuth herdado exige revisão antes do lançamento.
- Use o ambiente de homologação autorizado. A lista de servidores do pack aponta para a rede pública.

## Compilação local

Use JDK 21, Gradle 8.14.3, SDK 34, Build Tools 36.0.0 e NDK 28.2.13676358. Defina ANDROID_HOME. O script abaixo extrai apenas o runtime Java 8 auxiliar da versão upstream verificada e compila o launcher a partir deste código. A assinatura de depuração pertence ao ambiente de compilação.

```sh
bash lab/build.sh
```

O resultado fica em `app_pojavlauncher/build/outputs/apk/debug/`. Para testar sem dispositivo, defina JSON_JAR com o caminho de org.json 20250517 e execute `bash lab/test.sh PASTA_DO_PACK distribution.json fabric-profile.json` usando os arquivos da versão revisada. O teste cobre respostas de titularidade simuladas, instalação, repetição, corrupção, retomada e reparo.

## Origem e licenças

Fork do [Amethyst Android 1.1.7](https://github.com/AngelAuraMC/Amethyst-Android/tree/1.1.7) de AngelAuraMC, derivado do PojavLauncher. A base é o commit `56194e3d317a407c452dfc243722877bf552cf83`. Consulte a [LGPLv3](LICENSE), os [créditos e avisos originais](AMETHYST.md#license) e as licenças dos componentes de terceiros. As alterações BigBangCraft abrangem a interface, distribuição, perfil, controles, limites de memória, titularidade e build. A revisão de redistribuição dos componentes nativos continua em aberto.

Projeto independente, sem afiliação oficial à Mojang ou à Microsoft.
