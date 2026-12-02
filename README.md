# Início Acessível — launcher Android

Projeto Android nativo em Kotlin para ser uma tela inicial acessível a pessoas cegas e com baixa visão.

## Versão 1.3 — acessibilidade aprimorada em desenvolvimento

- Leitura semântica aprimorada para TalkBack: títulos identificados como cabeçalhos, controles com papel de botão e estados selecionado/não selecionado.
- Gerenciador de arquivos reorganizado com ações principais separadas das ferramentas avançadas, rótulos acessíveis e botões nativos para TalkBack.
- O serviço experimental de leitura deixa de disputar a fala quando detecta TalkBack ou outro leitor de telas habilitado.
- Navegação inferior com quatro áreas principais.
- Gaveta de aplicativos com pesquisa, ícones e linhas de toque maiores.
- Atalhos para o gerenciador de arquivos e configurações do Android.
- Componentes nativos com descrições, estados acessíveis, foco e feedback sonoro de clique do sistema.
- Central de atualizações com versão instalada, estado da conexão, notas e link de download.
- Consulta de manifesto JSON sem cache e com validação básica de versão e URL HTTPS.
- Notificação do Android quando uma versão mais nova é anunciada.

## Canal de atualizações

O manifesto oficial fica em `updates/latest.json`. O workflow publica o APK com o nome estável `Inicio-Acessivel.apk` em cada GitHub Release e atualiza automaticamente o endereço do download, o endereço das notas, o SHA-256 e a data de publicação no manifesto.

O repositório é público e o manifesto pode ser consultado sem token em HTTPS. O workflow publica o APK em uma GitHub Release e atualiza o manifesto público após cada compilação.

Mais detalhes: [documentação do canal](updates/README.md).

## Acessibilidade e limites

A interface usa Views nativas do Android, áreas de toque maiores, descrições, títulos semânticos, estados de controles e foco para leitores de tela. O launcher declara as categorias HOME e DEFAULT para poder ser escolhido como tela inicial padrão do Android. A gaveta lista os aplicativos que o Android disponibiliza para inicialização. Os efeitos de clique usam o feedback sonoro padrão do sistema.

A barra de notificações e os controles rápidos continuam sendo controlados pelo Android; o launcher não substitui nem imita o painel do sistema.

Ainda precisam de implementação e testes: gestos próprios do launcher, favoritos e organização configurável, widgets, leitura de ícones e rótulos de forma mais completa, download assistido do APK e testes reais com TalkBack em diferentes aparelhos. A notificação de atualização depende da permissão do Android 13 ou superior.

## Versão 1.3

Esta versão incrementa o código para 13 e mantém o mesmo identificador do aplicativo, permitindo a atualização da instalação 1.2. A compatibilidade como tela inicial padrão é oferecida pelo filtro HOME/DEFAULT; isso não transforma o aplicativo em leitor de telas nem substitui o TalkBack.

## Compilação

O workflow `.github/workflows/android.yml` compila o APK de depuração na branch `main`, guarda o artefato quando a cota permite e publica o APK numa GitHub Release. O APK de depuração é destinado a testes e não equivale a uma versão final assinada para distribuição ampla.


## Início Acessível 2.0.1 Beta

Esta versão usa um manifesto exclusivo de avisos remotos em `updates/remote-notices.json`, separado do manifesto de atualizações `updates/latest.json`. A consulta de avisos ignora cache HTTP e registra falhas no Logcat para facilitar o diagnóstico.
