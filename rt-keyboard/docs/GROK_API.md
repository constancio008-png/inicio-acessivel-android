# RT Keyboard — integração Groq Cloud

## Configuração no aplicativo

1. Abra Configurações do RT Keyboard.
2. Entre em **Groq Cloud — ditado inteligente**.
3. Toque em **Obter chave de API na Groq Cloud**.
4. Crie uma chave em https://console.groq.com/keys e copie-a.
5. Volte ao RT Keyboard, cole a chave (prefixo `gsk_`) e toque em **Testar conexão e ativar Groq Cloud**.
6. A chave só é gravada depois que a autenticação com a API for confirmada.

Console/API Keys: https://console.groq.com/keys

## API e ditado

- URL base: `https://api.groq.com/openai/v1`.
- Teste de conexão: `GET /models`, valida a chave e lista modelos disponíveis sem gerar uma resposta.
- Ditado por voz: `POST /audio/transcriptions`.
- Modelo de transcrição: `whisper-large-v3-turbo`.
- Idioma enviado: `pt`; formato de resposta: `json`.
- Áudio: arquivo M4A/AAC, enviado em multipart/form-data.

O ditado é push-to-talk: toque para começar a gravar e toque novamente para finalizar e enviar a gravação para transcrição. O limite local é de 120 segundos. O áudio só é enviado depois da finalização explícita.

## Segurança

- A chave é cifrada com AES-GCM e uma chave não exportável do Android Keystore.
- A chave é enviada somente no cabeçalho HTTPS Authorization para api.groq.com.
- A chave anterior da xAI não é reutilizada. Cadastre uma nova chave Groq Cloud.
- O arquivo temporário de áudio é apagado após a transcrição ou falha.
- O uso da API está sujeito aos limites e preços da conta Groq Cloud.

## TalkBack

As teclas substituem o rótulo padrão da ação de clique por descrições como **Inserir letra A**, **Inserir número 1** e **Apagar palavra anterior**. Isso personaliza o anúncio da ação naquele controle; não altera o gesto global de toque duplo nem as configurações gerais do TalkBack.

## Referências oficiais

- Quickstart e criação de chaves: https://console.groq.com/docs/quickstart
- Referência da API: https://console.groq.com/docs/api-reference
- Speech-to-Text: https://console.groq.com/docs/speech-to-text
