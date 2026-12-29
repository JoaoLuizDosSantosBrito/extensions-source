# Illusia

Extensão para ler no [Mihon](https://mihon.app) as novels em português do site [illusia.com.br](https://illusia.com.br).
O texto dos capítulos é desenhado em páginas, com a aparência que você escolher.

Projeto pessoal, sem vínculo com o Illusia, o Mihon ou o Keiyoushi. As obras pertencem aos seus autores e tradutores.

## O que faz

- Lista as novels mais comentadas e os lançamentos.
- Busca por título em português e, em parte das novels traduzidas, também em inglês.
- Filtra por gênero, nacionalidade, status e classificação, com escolha da ordem.
- Mostra os capítulos em ordem numérica, com volumes quando a novel tem.
- Mostra as imagens no ponto do texto em que aparecem.
- Numera as notas do tradutor e as reúne no fim do capítulo.
- Permite mudar tema, fonte, tamanho da letra, espaçamento e margens nas configurações da extensão.

## Limites

- Capítulos protegidos por senha no site não abrem.
- Muitas imagens ficam em outros sites. Se uma delas sair do ar, a página dela não carrega.
- Capítulos já abertos ou baixados mantêm a aparência antiga até limpar o cache ou baixar de novo.
- Novels adicionadas ao site depois de uma versão só ganham busca em inglês na versão seguinte.

## Versões

### 1.6.3 (28/12/2026)

- Primeira versão para distribuição, com a assinatura definitiva. As funções são as mesmas da 1.6.2.

### 1.6.2 (28/12/2026)

- Os capítulos agora mostram as imagens, com a legenda abaixo quando existe.
- 87 novels podem ser encontradas também pelo título em inglês ou no idioma original.

### 1.6.1 (28/12/2026)

Primeira versão:

- Listas, busca em português e filtros.
- Lista completa de capítulos, em ordem numérica.
- Leitura em páginas de texto, com aparência configurável.
- Notas do tradutor no fim do capítulo.

## Testes

Parte dos testes usa páginas salvas do site, que não estão no repositório. Eles são pulados se a variável
`ILLUSIA_PAGES` não indicar a pasta delas.

```
./gradlew :src:pt:illusia:testDebugUnitTest
```
