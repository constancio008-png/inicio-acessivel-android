# Leitor Brasil — versão 3.0 de desenvolvimento

Aplicativo Android nativo em Kotlin, mantido em seu diretório de projeto próprio dentro deste repositório.

## O que mudou nesta revisão ampla

### Arquitetura de acessibilidade e gestos
- Declara explicitamente `canRequestTouchExplorationMode=true`, requisito do Android para solicitar exploração por toque.
- Registra eventos `TYPE_VIEW_HOVER_ENTER` e `TYPE_VIEW_HOVER_EXIT`; ao explorar com o dedo, tenta focar e descrever o item sob o dedo.
- Mantém navegação por foco de acessibilidade, separada do foco de teclado.
- Faz navegação linear pela árvore de acessibilidade com uma chave estável por ID, classe, texto e limites na tela.
- Adiciona tratamento de gestos para avançar/voltar, ler a tela, repetir fala e interromper.
- Reforça limpeza de nós de acessibilidade, controle de fala e sons de interação.

### Seis temas sonoros completos
Há seis temas selecionáveis: Clássico, Cristal, Suave, Radar, Retrô e Festival. Cada tema tem 15 sinais sonoros distintos para foco, navegação, seleção, confirmação, alerta, erro, sucesso, rolagem, marcado, desmarcado, pressão longa, notificação, início, fim e alteração de texto. Os sinais são sintetizados localmente e armazenados em cache WAV; os temas variam em timbre, frequência e envelope. Não são seis sinais únicos nem seis pacotes externos já baixados: são seis conjuntos sonoros completos gerados pelo próprio app.

### Outros recursos
- Leitura contextual dos rótulos, estados e tipos de controles.
- Leitura dos elementos acessíveis da janela atual.
- Comandos para foco anterior/próximo, repetir/interromper fala e ajustar velocidade.
- Anúncios de alterações em campos de texto com pequeno atraso para reduzir repetições.
- Voz em português brasileiro usando o motor de síntese instalado no Android.
- Leitura local, sem envio do conteúdo da tela para servidores.
- Compilação automatizada via GitHub Actions.

## Compilação
O workflow `.github/workflows/leitor-brasil-android.yml` compila o APK de depuração e publica o artefato `leitor-brasil-v3.0-debug-apk`.

## Ativação e segurança do teste
1. Instale o APK e ative o serviço em Configurações > Acessibilidade.
2. Desative temporariamente outros leitores de tela com exploração por toque enquanto testa o Leitor Brasil. Não use dois leitores com esse modo ativo ao mesmo tempo.
3. Confirme a navegação por toque, toque duplo, deslizes e campos de edição.
4. Mantenha uma forma acessível de voltar às configurações e reativar seu leitor atual.

## Limitações conhecidas
Esta é uma versão de desenvolvimento, ainda não um substituto validado do TalkBack. O Android e alguns fabricantes podem variar no reconhecimento e encaminhamento de gestos; certos aplicativos não expõem toda a árvore de acessibilidade. A voz usa o motor instalado no Android, não um modelo neural próprio. O comportamento deve ser testado em aparelho real antes do uso diário.
