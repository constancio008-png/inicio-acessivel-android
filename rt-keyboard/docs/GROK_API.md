# RT Keyboard — integração Grok da xAI

## Configuração no aplicativo

1. Abra Configurações do RT Keyboard.
2. Entre em **Grok — ditado inteligente**.
3. Toque em **Obter chave de API na xAI** e entre no Console oficial.
4. Crie uma chave na página API Keys e copie-a.
5. Volte ao RT Keyboard, cole a chave no campo protegido e toque em **Testar conexão e ativar Grok**.
6. A chave só é gravada depois que a chamada real à API retorna sucesso.

Console: https://console.x.ai/team/default/api-keys

## Segurança e privacidade

- A chave é cifrada com AES-GCM e uma chave não exportável do Android Keystore.
- O aplicativo envia a chave somente no cabeçalho HTTPS Authorization para api.x.ai.
- O teste de conexão usa Responses API com `store=false`.
- O ditado só grava depois do toque explícito no botão de microfone.
- Ao finalizar, o arquivo de áudio temporário é enviado à API de Speech-to-Text da xAI e removido localmente.
- O usuário pode apagar a chave nas configurações.
- O uso da API é cobrado conforme os preços e limites da conta xAI. O áudio é processado pelos serviços da xAI.

## Endpoints utilizados

- Teste de chave e disponibilidade do modelo: `POST https://api.x.ai/v1/responses`, modelo `grok-4.7`.
- Ditado por voz em lote: `POST https://api.x.ai/v1/stt`, modelo `grok-voice-transcribe-2.0`, idioma `pt`, normalização de texto ativada.

O ditado atual é push-to-talk: toque para começar a gravar e toque novamente para finalizar e enviar a gravação para transcrição. O limite local de gravação é de 120 segundos.

## TalkBack

As teclas do teclado substituem o rótulo padrão da ação de clique com descrições como **Inserir letra A**, **Inserir número 1** e **Apagar palavra anterior**. Isso personaliza o anúncio da ação naquele controle; não altera o gesto global de toque duplo nem as configurações gerais do TalkBack.

## Referências oficiais

- API Responses: https://docs.x.ai/developers/rest-api-reference/inference/responses
- Speech-to-Text: https://docs.x.ai/developers/rest-api-reference/inference/voice
- Console e chaves: https://console.x.ai/team/default/api-keys
