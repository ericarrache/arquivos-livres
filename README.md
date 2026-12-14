# Arquivos Livres

Gerenciador de arquivos para Android **sem anúncios, sem rastreadores e sem permissão de internet**. Código aberto (GPL-3.0).

O app nem declara a permissão `INTERNET` no manifesto: ele não tem como enviar nada para fora do aparelho.

## Recursos

- Navegação por pastas, com trilha de caminho clicável, armazenamento interno e cartão SD/USB
- Copiar, recortar, colar, renomear, criar pasta/arquivo, excluir
- Seleção múltipla (segure em um item)
- Lixeira própria (itens ficam 30 dias; dá para desligar)
- Compactar em ZIP e extrair ZIP
- Busca por nome dentro da pasta (inclui subpastas)
- Categorias: imagens, vídeos, áudio, documentos, APKs e compactados
- Miniaturas de imagens, compartilhar, abrir com outros apps, detalhes
- Ordenação por nome, data, tamanho ou tipo; mostrar arquivos ocultos
- Tema claro/escuro e cores dinâmicas (Android 12+); português e inglês

## Instalar

Baixe o `arquivos-livres.apk` na aba [Releases](../../releases) (release "Última versão", atualizada a cada push na `main`) e abra no celular. Android 8.0 ou superior.

Na primeira abertura o app pede o acesso a "todos os arquivos", necessário para qualquer gerenciador de arquivos.

## Compilar

Precisa do JDK 17 e do Android SDK (ou só abra no Android Studio):

```
./gradlew assembleRelease
```

O APK sai em `app/build/outputs/apk/release/`. O GitHub Actions faz isso a cada push; ao criar uma tag `v*` (ex.: `v1.0.1`) o APK é publicado em Releases.

## Sobre a assinatura

O arquivo `release.keystore` do repositório é uma chave **pública**, usada só para que todas as versões tenham a mesma assinatura e as atualizações instalem por cima. Ela não protege contra alguém que publique um APK com a mesma assinatura. Se for distribuir sua própria versão, gere a sua chave e troque `signingConfigs` em `app/build.gradle.kts`.

## Licença

GPL-3.0, veja [LICENSE](LICENSE).
