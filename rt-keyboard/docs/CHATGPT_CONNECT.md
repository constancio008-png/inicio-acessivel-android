# RT Connect — OpenAI Codex no Android

## Autorização sem domínio próprio

O RT Keyboard usa o fluxo de cliente open-source da OpenAI. Esse fluxo não exige domínio público, callback HTTPS, client secret ou chave de API.

O aplicativo abre o navegador do sistema e recebe o retorno em um servidor HTTP temporário vinculado exclusivamente a `127.0.0.1` no próprio aparelho. A documentação oficial especifica o callback `http://127.0.0.1:1455/auth/callback`; o tráfego não sai do dispositivo. O app usa PKCE S256, state e nonce novos por tentativa.

## Fluxo implementado

1. Primeira autorização usa `client_id=dynamic_agent_client`, `agent_name_hint=RT Keyboard` e um `ext_agent_host_id` persistente por instalação.
2. O app inicia o listener local em `127.0.0.1:1455) antes de abrir o navegador.
3. Solicita `openid profile email offline_access resource.invoke chatgpt.tokens.use.direct`.
4. Valida o state e troca o código usando o client ID emitido no callback e o PKCE verifier.
5. Valida a assinatura do ID token usando as chaves JWKS da OpenAI, issuer, audience, expiração e nonce.
6. Confirma que o escopo `chatgpt.tokens.use.direct` foi concedido.
7. Armazena tokens e identidade criptografados com AES-GCM usando uma chave do Android Keystore.

O usuário pode consultar o status da conta ou desconectar a sessão nas configurações do RT Connect. Nunca solicitamos senha, chave de API ou token manualmente.

## Limite atual: execução Codex

A autorização da conta não significa que o runtime Codex esteja executando no Android. O app-server exige um processo local compatível com a ABI do aparelho e comunicação JSON-RPC por stdin/stdout. O repositório ainda precisa de um binário Codex Android arm64-v8a, empacotamento e testes no Android 14, além do cliente de eventos e aprovações. Até essa etapa, a interface deve informar que a conta está conectada, mas a execução Codex está em preparação.

## Documentação oficial

- Fluxo open-source, registro dinâmico, callback loopback, troca e validação de tokens: https://developers.openai.com/siwc/token-sharing-open-source/sign-in
- Sessões e contas: https://developers.openai.com/siwc/token-sharing-open-source/accounts-and-sessions
- Codex app-server: https://developers.openai.com/siwc/token-sharing-open-source/codex-app-server
- Limitações da prévia: https://developers.openai.com/siwc/token-sharing-open-source/preview-limitations
- Guia geral de app móvel (fluxo de identidade com cliente OAuth registrado): https://developers.openai.com/siwc/native-mobile

## Segurança

- O listener só vincula `127.0.0.1`, nunca `0.0.0.0).
- O listener é aberto apenas durante a autorização e fechado após o callback.
- Cada tentativa gera state, nonce e PKCE verifier aleatórios.
- Tokens não são escritos em logs nem enviados ao GitHub.
- As credenciais locais são protegidas por chave AES do Android Keystore.
