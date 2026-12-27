# BigBangCraft Launcher • Android

![Porto de BigMonCraft](app_pojavlauncher/src/main/res/drawable-nodpi/bbc_porto.webp)

**Além das Ruínas** · Minecraft Java 1.21.1 · Fabric Loader 0.20.1 · Canal oficial do BigMonCraft

Prévia de desenvolvimento para celulares Android ARM64. A tela de início usa a arte do Porto, o símbolo e as cores do [launcher de PC](https://github.com/BigBangcraft-server/BigBangCraftLauncher). O APK de laboratório ainda depende de validação em aparelho real. Não há versão estável.

## Como funciona

1. Entre com uma conta Microsoft com direito ao Minecraft Java. Contas locais ou de demonstração não iniciam o jogo.
2. **Instalar** consulta o [manifesto do servidor](https://bigbangcraft.com.br/launcher/pack/distribution.json), confere a compatibilidade da revisão ativa e baixa os arquivos de cada origem. O APK não contém o jogo ou o modpack.
3. **Jogar BigMonCraft** confere a instalação, preserva configurações mutáveis e seleciona o perfil. Os controles incluem Lançar, Equipe e setas.
4. **Atualizar** e **Reparar arquivos** conferem todos os arquivos da versão publicada. O instalador reaproveita arquivos válidos, baixa o que mudou e ativa a nova pasta após verificar a integridade. **Notas do pack** mostra as informações do servidor.

## Publicação de mods pelo mesmo canal do PC

A partir da Prévia 3, basta publicar uma nova versão compatível no canal existente do PC. Não há ZIP exclusivo para Android. O aplicativo consulta o canal ao exibir o menu e novamente antes de instalar, jogar, atualizar ou reparar. Não existe atualização silenciosa em segundo plano.

- O exportador mantém a revisão em `/launcher/pack/releases/<versão>-<12 hex>/`. O endereço estável `/launcher/pack/distribution.json` seleciona a revisão ativa. Versão, módulos e notas vêm do servidor `bigmoncraft`. O app aceita notas simples ou a entrada correspondente no histórico.
- O aplicativo usa o caminho lógico, URL HTTPS, tamanho e SHA-256 de cada módulo File. O conteúdo vem do Modrinth ou ForgeCDN. Configurações, licenças e o Addons próprio podem vir do servidor oficial. Não copie JARs de terceiros para o site. Minecraft e as bibliotecas do jogo continuam a cargo do Amethyst.
- A confiança na origem do manifesto depende do HTTPS do domínio oficial. O formato atual não inclui assinatura digital independente. O SHA-256 identifica a revisão e protege os arquivos contra divergências. Cada tentativa trabalha com um único manifesto. URLs de outra revisão, destinos inseguros, arquivos repetidos ou dependências obrigatórias ausentes impedem a ativação.
- Uma pasta temporária por revisão permite retomar arquivos já verificados. Mod removido não entra na pasta nova. O perfil anterior permanece em disco. O botão de reparo pode reaproveitá-lo como base para a versão ativa. A troca preserva options.txt e controles de toque. Mundos, screenshots e alterações locais das configurações dos mods não migram automaticamente. Há necessidade de espaço para duas cópias. Pastas antigas não são apagadas automaticamente.
- A compatibilidade atual exige o esquema 1.0.0, Minecraft 1.21.1, Fabric Loader 0.20.1, Java 21, servidores e origens previstos. Mudanças desse contrato precisam de revisão do aplicativo. Uma troca normal de mods, configurações ou recursos dentro do contrato dispensa um novo APK.

No teste 1.0.14 → 1.0.15, 547 arquivos foram reutilizados e três baixados do canal público. O teste verificou a remoção do JAR anterior da pasta nova e uma segunda execução sem transferência de módulos. A validação foi executada na JVM do computador.

## Antes do primeiro teste

- Android 10 ou superior, sistema de 64 bits ARM, páginas de 4 KiB. Confira com `adb shell getconf PAGE_SIZE` (4096). Há bibliotecas nativas ainda sem alinhamento para 16 KiB.
- Sugerimos 8 GB de RAM e 6 GB livres para o ensaio. Na versão 1.0.15 há 92 mods, incluindo Cobblemon 1.8.4 e os recursos CCC. O Sodium pode apresentar falhas gráficas. Áudio, consumo de memória e reconexão aguardam validação.
- Teste em aparelho secundário. Não compartilhe tokens, senhas, capturas de login ou logs completos. O aplicativo de desenvolvimento é depurável. O runtime móvel Java 21.0.1 tem digest fixado e requer atualização antes da distribuição estável. O cliente OAuth herdado exige revisão antes do lançamento.
- Use o ambiente de homologação autorizado. A lista de servidores do pack aponta para a rede pública.

## Compilação local

Use JDK 21, Gradle 8.14.3, SDK 34, Build Tools 36.0.0 e NDK 28.2.13676358. Defina ANDROID_HOME. O script abaixo extrai apenas o runtime Java 8 auxiliar da versão upstream verificada e compila o launcher a partir deste código. A assinatura de depuração pertence ao ambiente de compilação.

```sh
bash lab/build.sh
```

O resultado fica em `app_pojavlauncher/build/outputs/apk/debug/`. Para testar sem dispositivo, defina JSON_JAR com o caminho de org.json 20250517 e execute `bash lab/test.sh PASTA_DO_PACK distribution.json fabric-profile.json` usando os arquivos da versão revisada. O teste cobre respostas de titularidade simuladas, instalação, repetição, corrupção, retomada e reparo.

O quarto argumento opcional de lab/test.sh é o diretório de exportação 1.0.14. Esse ensaio histórico consulta a rede e pressupõe que a versão ativa ainda seja 1.0.15.

## Origem e licenças

Fork do [Amethyst Android 1.1.7](https://github.com/AngelAuraMC/Amethyst-Android/tree/1.1.7) de AngelAuraMC, derivado do PojavLauncher. A base é o commit `56194e3d317a407c452dfc243722877bf552cf83`. Consulte a [LGPLv3](LICENSE), os [créditos e avisos originais](AMETHYST.md#license) e as licenças dos componentes de terceiros. As alterações BigBangCraft abrangem a interface, distribuição, perfil, controles, limites de memória, titularidade e build. A revisão de redistribuição dos componentes nativos continua em aberto.

Projeto independente, sem afiliação oficial à Mojang ou à Microsoft.
