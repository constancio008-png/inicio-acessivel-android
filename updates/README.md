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

## Comunicados remotos

O aplicativo consulta `notices.json` enquanto está aberto (a cada cinco minutos). Cada comunicado ativo aparece em uma janela acessível e só deixa de ser exibido naquele aparelho depois que a pessoa ativa **Entendi**.

Formato:

```json
{
  "schemaVersion": 1,
  "notices": [
    {
      "id": "manutencao-2026-12",
      "title": "Comunicado importante",
      "message": "Texto do comunicado.",
      "active": true
    }
  ]
}
```

Use um `id` novo para cada comunicado. Para retirar um aviso, altere `active` para `false` ou remova-o da lista. O aplicativo não mostra o mesmo `id` novamente depois da confirmação.

## Atualizador integrado

Quando há uma versão superior, o aplicativo oferece o download dentro da própria interface. O progresso apresenta quantidade recebida, velocidade aproximada e tempo restante; antes de abrir o instalador do Android, o APK é validado pelo SHA-256 do manifesto. A instalação continua exigindo a confirmação do Android e a autorização de instalação de fontes desconhecidas, quando aplicável.

A consulta automática ocorre enquanto o launcher está em primeiro plano. Para notificações em tempo real com o aplicativo totalmente fechado, será necessário integrar um serviço push como Firebase Cloud Messaging.
