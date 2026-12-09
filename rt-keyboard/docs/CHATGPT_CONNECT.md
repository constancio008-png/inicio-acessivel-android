# RT Connect — OpenAI Codex no Android

## Estado da integração

A integração ainda não está pronta para autenticar usuários nem iniciar o Codex app-server. Este documento descreve a arquitetura correta para o aplicativo Android nativo; não representa uma conexão já funcional.

## 1. Autorização no Android

Para um aplicativo Android nativo, a documentação da OpenAI orienta abrir o fluxo no navegador do sistema, preferencialmente Chrome Custom Tabs, e usar um callback HTTPS associado ao aplicativo (Android App Link) ou um callback HTTPS em um backend próprio.

Não reutilizar automaticamente o fluxo de loopback de desktop como se fosse a configuração Android nativa. O app precisa de:

- Um OAuth public client registrado para o ambiente Android.
- Um redirect HTTPS exato cadastrado nesse cliente.
- Um domínio HTTPS controlado pela equipe e configurado como Android App Link, incluindo `.well-known/assetlinks.json`, ou um backend HTTPS para receber o callback.
- PKCE S256, state e nonce novos em cada tentativa.
- Validação do ID token (assinatura JWKS, issuer, audience, expiração e nonce).
- Verificação dos escopos concedidos antes de permitir uso do plano ChatGPT.
- Tokens protegidos pelo Android Keystore, renovação, revogação e desconexão.

Escopos necessários para pedir uso do plano ChatGPT: `openid profile email offline_access resource.invoke chatgpt.tokens.use.direct`. O usuário precisa conceder explicitamente `chatgpt.tokens.use.direct`; uma autenticação de identidade sem esse escopo não permite inferência com o plano.

## 2. Codex app-server

A integração documentada com Codex app-server exige iniciar um processo filho local e comunicar-se com ele por stdin/stdout usando JSON-RPC delimitado por linhas. O processo recebe o access token por `ACCESS_TOKEN` e deve ser iniciado com o provider `openai_chatgpt_plan`, base URL `https://api.openai.com/v1`, wire API `responses` e autenticação OpenAI desativada no provider.

No Android, isso exige um binário Codex compilado para a ABI do aparelho, empacotado e validado como processo filho, além de uma estratégia segura de execução e permissões. O projeto ainda não contém esse runtime Android. Não tentar iniciar um executável Linux desktop no Android nem afirmar que o app-server está funcionando apenas porque o OAuth foi autorizado.

## 3. Próximas etapas obrigatórias

1. Definir e registrar o public OAuth client Android e seu redirect HTTPS.
2. Publicar e verificar o Android App Link ou disponibilizar o backend de callback.
3. Implementar OAuth, validação OIDC, armazenamento seguro e renovação.
4. Compilar/obter o runtime Codex para Android arm64-v8a e validar sua execução no Android 14.
5. Implementar o cliente JSON-RPC, streaming de eventos, threads, interrupção e aprovações.
6. Testar uma inferência real com o plano ChatGPT e tratar erros/limites documentados.

## Documentação oficial

- Android nativo: https://developers.openai.com/siwc/native-mobile
- Fluxo de autorização OSS: https://developers.openai.com/siwc/token-sharing-open-source/sign-in
- Sessões e renovação: https://developers.openai.com/siwc/token-sharing-open-source/profiles-and-sessions
- Codex app-server: https://developers.openai.com/siwc/token-sharing-open-source/codex-app-server
- Limitações: https://developers.openai.com/siwc/token-sharing-open-source/preview-limitations
