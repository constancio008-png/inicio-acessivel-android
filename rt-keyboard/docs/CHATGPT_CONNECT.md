# RT Connect — autenticação ChatGPT

## Objetivo

Permitir que o RT Keyboard use recursos de IA elegíveis com a autorização da própria conta ChatGPT, sem pedir ao usuário uma chave de API.

## Fluxo escolhido para Android

A documentação oficial de Sign in with ChatGPT para aplicativos móveis orienta:
1. Abrir a autorização no navegador do sistema / Chrome Custom Tabs. Não usar WebView embutida.
2. Usar OAuth 2.0 Authorization Code com PKCE, `state` e `nonce` novos em cada tentativa.
3. Receber o callback por Android App Link HTTPS registrado para o cliente OAuth público.
4. Conferir o `state` e trocar o código usando o mesmo `redirect_uri` e o `code_verifier`.
5. Validar assinatura, emissor, audiência, validade e nonce do ID token.
6. Guardar tokens em armazenamento protegido pelo Android Keystore.
7. Só habilitar inferência se a resposta de token conceder `chatgpt.tokens.use.direct`.
8. Renovar tokens com segurança e permitir desconectar a conta.

Documentação:
- https://developers.openai.com/siwc/native-mobile
- https://developers.openai.com/siwc/token-sharing-open-source
- https://developers.openai.com/siwc/token-sharing-open-source/sign-in
- https://developers.openai.com/siwc/token-sharing-open-source/errors-and-recovery

## Requisitos antes de ativar o botão

- Registrar um cliente OAuth público para Android no painel OpenAI.
- Definir e verificar um domínio HTTPS controlado pela RT Technology Group para o Android App Link.
- Registrar a URL exata de callback no cliente OAuth.
- Concluir a revisão/publicação exigida pela OpenAI para o cliente.
- Testar com uma conta e workspace elegíveis.

A documentação da OpenAI informa que não existe SDK nem exemplo oficial dedicado para iOS/Android neste fluxo. Portanto, a implementação nativa deve usar uma biblioteca OAuth/OIDC mantida e seguir integralmente os requisitos de segurança.

## Importante

O fluxo de código de dispositivo do Codex App Server não é automaticamente intercambiável com o fluxo OAuth nativo de um aplicativo Android. Não reutilizar tokens privados de outro aplicativo, não extrair credenciais do AccessiMind e não inserir segredos no APK.

O RT Keyboard ainda não envia solicitações de IA usando uma conta ChatGPT. A conexão será ativada somente depois de completar o registro OAuth, a validação de tokens e o armazenamento seguro.
