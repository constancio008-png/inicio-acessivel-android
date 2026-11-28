# Início Acessível — launcher Android

Projeto Android nativo em Kotlin para ser uma tela inicial acessível a pessoas cegas e com baixa visão.

## Versão 1.1 em desenvolvimento

- Tela inicial redesenhada com identidade visual, cabeçalho em degradê e cartões de acesso rápido em grade.
- Navegação inferior com quatro áreas principais.
- Gaveta de aplicativos com pesquisa, ícones e linhas de toque maiores.
- Atalhos para o gerenciador de arquivos e configurações do Android.
- Componentes nativos com descrições de acessibilidade, foco e feedback sonoro de clique do sistema.
- Central de atualizações com versão instalada, estado da conexão, notas e link de download.
- Consulta de manifesto JSON sem cache e com validação básica de versão e URL HTTPS.
- Notificação do Android quando uma versão mais nova é anunciada.

## Canal de atualizações

O manifesto oficial fica em `updates/latest.json`. O workflow publica o APK com o nome estável `Inicio-Acessivel.apk` em cada GitHub Release e atualiza automaticamente o endereço do download, o endereço das notas, o SHA-256 e a data de publicação no manifesto.

**Atenção: o repositório está privado.** O APK não consegue ler um arquivo raw de um repositório privado sem credenciais, e nenhum token deve ser embutido no aplicativo. Para ativar a consulta remota em aparelhos, o manifesto precisa ser hospedado num endereço HTTPS público ou o repositório precisa se tornar público. A publicação automática das releases já está preparada, mas a disponibilidade pública do servidor ainda depende dessa decisão de hospedagem.

Mais detalhes: [documentação do canal](updates/README.md).

## Acessibilidade e limites

A interface usa Views nativas do Android, áreas de toque maiores, descrições e foco para TalkBack. A gaveta lista os aplicativos que o Android disponibiliza para inicialização. Os efeitos de clique usam o feedback sonoro padrão do sistema.

A barra de notificações e os controles rápidos continuam sendo controlados pelo Android; o launcher não substitui nem imita o painel do sistema.

Ainda precisam de implementação e testes: gestos próprios do launcher, favoritos e organização configurável, widgets, leitura de ícones e rótulos de forma mais completa, download assistido do APK e testes reais com TalkBack em diferentes aparelhos. A notificação de atualização depende da permissão do Android 13 ou superior.

## Compilação

O workflow `.github/workflows/android.yml` compila o APK de depuração na branch `launcher-primeira-versao`, guarda o artefato quando a cota permite e publica o APK numa GitHub Release. O APK de depuração é destinado a testes e não equivale a uma versão final assinada para distribuição ampla.
