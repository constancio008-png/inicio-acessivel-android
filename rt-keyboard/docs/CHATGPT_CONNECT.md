# RT Connect — OpenAI Codex

O RT Keyboard não deve pedir a senha da conta ChatGPT nem embutir uma chave de API no APK.

## Fluxo seguro
A integração nativa exige cliente OAuth público registrado para Android, Authorization Code + PKCE, state/nonce por tentativa, callback HTTPS por Android App Link verificado, validação OIDC e armazenamento protegido pelo Android Keystore. A autorização deve ocorrer no navegador do sistema, nunca em WebView embutida.

A tela de configurações reserva a área RT Connect. Até o registro oficial, o botão informa os pré-requisitos e não simula login nem coleta credenciais.

## Dados necessários para concluir
- Client ID público emitido para o aplicativo Android.
- Domínio HTTPS controlado pela RT Technology Group e arquivo de associação Android App Links.
- Redirect URI exato cadastrado e aprovado pela OpenAI.
- Confirmação dos escopos e elegibilidade de uso direto de tokens.

Não confundir o login do Codex CLI/App Server com OAuth móvel autorizado para aplicativos de terceiros. Não extrair tokens de outros aplicativos.

Referências:
- https://developers.openai.com/siwc/native-mobile
- https://developers.openai.com/siwc/token-sharing-open-source
