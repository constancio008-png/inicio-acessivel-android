# Canal de atualizações — Início Acessível

O arquivo `latest.json` é o manifesto consumido pelo aplicativo.

## Campos

- `schemaVersion`: versão do formato do manifesto.
- `appId`: identificador Android que o cliente deve validar.
- `versionCode` e `versionName`: versão publicada.
- `minimumSupportedVersionCode`: versão mínima compatível (reservado para política futura de atualização obrigatória).
- `downloadUrl`: link HTTPS direto para o APK da publicação.
- `releaseNotesUrl`: página de notas da versão.
- `sha256`: hash SHA-256 do APK publicado.
- `publishedAt`: data/hora UTC de publicação.
- `changelog`: resumo acessível das novidades.

## Publicação

O workflow Android compila o APK, publica os arquivos numa GitHub Release e, em seguida, atualiza automaticamente `downloadUrl`, `releaseNotesUrl`, `sha256` e `publishedAt` neste manifesto. O APK principal recebe sempre o nome `Inicio-Acessivel.apk`; o nome versionado também é mantido para histórico.

## Disponibilidade do endpoint

O aplicativo Android não deve conter tokens ou credenciais do GitHub. Por isso, o endereço raw do manifesto precisa ser público. Enquanto este repositório estiver privado, a consulta feita diretamente pelo aplicativo falhará para usuários sem autenticação. Para ativar as atualizações em aparelhos, publique este repositório ou hospede `latest.json` num endpoint HTTPS público. A publicação das Releases e o build podem continuar privados, mas o APK e o manifesto também precisarão estar acessíveis ao usuário final.

## Exemplo de manifesto

O arquivo `latest.json` da branch é a fonte oficial e é atualizado pelo workflow após cada publicação.
