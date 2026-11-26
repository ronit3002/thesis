# RealWorld example app, Spring Boot (gothinkster/spring-boot-realworld-example-app), commit ee17e31 (2022-06-08)

The GraphQL mutations for articles (src/main/java/io/spring/graphql/ArticleMutation.java).
updateArticle and deleteArticle load the article, then check
`if (!AuthorizationService.canWriteArticle(user, article)) throw new NoAuthorizationException();`
before the article is changed or deleted. The check is in the same function as the sink.

original/              ArticleMutation.java + AuthorizationService.java, unmodified
mut_no_delete_check/   same, the check before articleRepository.remove is removed (MUTATION; line numbers unchanged)

Policy: pc4-article-author.json (adapted pc4, USER, target article)
-> dominating_guard CheckUser before the sinks

Labels (concepts.yaml, one file for both folders; each name is given with and without `this.`):
- Receive (asset article): articleRepository.findBySlug (the article flows through Optional.orElseThrow)
- Store:   articleCommandService.updateArticle (line 63)
- Process: articleRepository.remove (line 112)
- CheckUser: AuthorizationService.canWriteArticle (lines 59, 108)

Not labelled on purpose: favorite/unfavorite (any user may do this, the article is not changed),
createArticle (no existing article).

## Expected

| Sink | original | mutation | correct |
|------|----------|----------|---------|
| 63 updateArticle | SATISFIED | SATISFIED | yes |
| 112 remove | SATISFIED | VIOLATED | yes |
| policy | SATISFIED | VIOLATED | |
