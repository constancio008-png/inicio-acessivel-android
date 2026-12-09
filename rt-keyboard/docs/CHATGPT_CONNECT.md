# RT Connect — OpenAI Codex e uso do plano ChatGPT

## Fluxo escolhido
Para um cliente open-source, a OpenAI documenta o fluxo Sign in with ChatGPT / token sharing. O primeiro vínculo usa registro dinâmico com `client_id=dynamic_agent_client`; não exige chave de API, segredo de cliente, Client ID pré-cadastrado ou domínio HTTPS próprio.

O aplicativo deve:
1. Gerar e persistir um `ext_agent_host_id` estável por instalação.
2. Iniciar callback HTTP local em `127.0.0.1` (porta 1455, caminho `/auth/callback`).
3. Gerar `state`, OIDC `nonce` e PKCE verifier aleatórios a cada tentativa.
4. Abrir o navegador do sistema em `https://auth.openai.com/api/accounts/authorize`, usando `client_id=dynamic_agent_client`, `agent_name_hint=RT Keyboard`, os escopos `openid profile email offline_access resource.invoke chatgpt.tokens.use.direct`, `resource=https://api.openai.com/v1` e PKCE S256.
5. Validar state, código e client_id emitido no callback; trocar o código no token endpoint com o mesmo redirect URI e verifier.
6. Validar assinatura JWKS, issuer, audience, expiração e nonce do ID token. Só habilitar uso do plano ChatGPT se o escopo `chatgpt.tokens.use.direct` tiver sido concedido.
7. Guardar access, refresh e ID tokens cifrados com chave do Android Keystore; implementar renovação, rotação, desconexão e limpeza segura.

O Client ID devolvido no primeiro callback é o ID dinâmico emitido e deve ser guardado para os próximos logins. Nunca guardar `dynamic_agent_client` como ID definitivo.

## Codex app-server
O app-server pode usar o access token autorizado como variável `ACCESS_TOKEN`, configurado com provider `openai_chatgpt_plan`, base URL `https://api.openai.com/v1` e wire API `responses`. O protocolo app-server usa JSON-RPC newline-delimited por stdin/stdout. Para Android, ainda é necessário fornecer e validar um runtime Codex compatível com a arquitetura e sandbox do aparelho; não fingir que um binário desktop funciona no Android. A autorização OAuth e a execução do app-server são etapas distintas.

## Segurança e privacidade
Não usar WebView embutida. Não registrar tokens em logs, não enviar tokens para analytics, não inserir segredos no APK. Validar os tokens antes de ativar IA. Usar `store:false` e `stream:true` nas solicitações compatíveis com o fluxo de plano ChatGPT.

## Documentação oficial
- https://developers.openai.com/siwc/token-sharing-open-source/sign-in
- https://developers.openai.com/siwc/token-sharing-open-source/accounts-and-sessions
- https://developers.openai.com/siwc/token-sharing-open-source/codex-app-server
- https://developers.openai.com/siwc/token-sharing-open-source/preview-limitations
