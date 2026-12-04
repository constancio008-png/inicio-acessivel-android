# Android Space 4.1 — migração total para Jetpack Compose

## Regra de versão
- A linha 4.0.x permanece estável na branch principal.
- A arquitetura 4.1 é desenvolvida isoladamente nesta branch.
- Não publicar APK nem alterar updates/latest.json a partir desta branch.
- Preservar applicationId br.com.arquivosacessiveis, dados locais, permissões, receivers, serviços, FileProvider e assinatura permanente.

## Estado inicial auditado
- O módulo já aplica o plugin Kotlin Compose e possui Compose BOM, Material 3 e activity-compose.
- LauncherActivity.kt ainda concentra a maior parte da interface em Views programáticas (LinearLayout, TextView, Button, GridLayout, ScrollView e diálogos Android).
- Há um ComposeView isolado para um banner; isso não caracteriza arquitetura Compose-only.
- MainActivity.kt, o gerenciador de arquivos, também usa Views.
- Existem chamadas a playSoundEffect(SoundEffectConstants.CLICK) na interface legada.
- WorkspaceRepository já separa persistência/modelo da apresentação e deve continuar como fonte de verdade.

## Arquitetura-alvo
- Activity principal com ComponentActivity.setContent { AndroidSpaceApp() }.
- UI organizada em ui/theme, ui/navigation, ui/screens e ui/components.
- Estado de tela via ViewModels/StateFlow e eventos unidirecionais.
- Repositórios existentes preservados para workspace, avisos, atualizações, previsão e preferências.
- Navegação Compose; launcher e gerenciador de arquivos convertidos para composables.
- Sem layouts XML de interface, sem ComposeView intermediário e sem sons padrão do Android na camada de UI.
- APIs Android (TTS, intents, permissões, FileProvider, AlarmManager/receivers) ficam em adaptadores de plataforma.

## Ordem de migração
1. Criar tema, componentes acessíveis, navegação e controlador de efeitos sonoros.
2. Migrar tela inicial, dock, páginas adaptativas e ações de acessibilidade.
3. Migrar gaveta de aplicativos, busca e pesquisa por voz.
4. Migrar menus, avisos, atualizações e configurações.
5. Migrar gerenciador de arquivos.
6. Extrair lógica Android para repositórios/adaptadores e remover Views/XML sem referências.
7. Adicionar testes Compose de semântica/TalkBack, navegação, persistência e regressão; compilar debug e release.
8. Só então definir versionName 4.1, versionCode superior ao último release e publicar pela pipeline existente.

## Critérios de aceite
- TalkBack anuncia rótulos curtos e ações claras; ordem de foco previsível.
- Nenhuma função atual desaparece; dados e configurações sobrevivem à atualização.
- Todas as ações têm equivalente acessível por toque e TalkBack.
- Nenhuma tela principal depende de XML/Views.
- Sons curtos, distintos por significado, ajustáveis e nunca substituem fala ou feedback de acessibilidade.
- Sons não tocam em cada movimento de foco do TalkBack.
- Build assinado com a chave permanente e atualização sobre a instalação existente validada.

## Efeitos sonoros — curadoria inicial
Fonte preferida: SFXMint, coleção Crisp UI, licença CC0 1.0 (uso comercial e sem atribuição; não redistribuir como biblioteca isolada). URLs e mapeamento em app/src/main/assets/ui-sounds/README.md.
Os arquivos binários ainda precisam ser adicionados e conferidos por duração, volume, formato e licença antes de habilitar o player em produção.
