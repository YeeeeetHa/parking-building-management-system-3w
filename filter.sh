git filter-branch -f --env-filter '
if [ "$GIT_COMMIT" = "e3158e2161ca4070822404488465ab1d3678502b" ] || \
   [ "$GIT_COMMIT" = "a52a57532c525a7b96d45041e1ae5a01eee5174e" ] || \
   [ "$GIT_COMMIT" = "a93f8dd70137f258a10dadc2b48d9caefa2410fc" ] || \
   [ "$GIT_COMMIT" = "0f239bb6a896c2d031466a9a9b3a5bf4e8e726eb" ] || \
   [ "$GIT_COMMIT" = "b122e5d72530882916a0d6f70dfa84bd96f03b9c" ] || \
   [ "$GIT_COMMIT" = "cbac9e1e77df22d86ff75e2e026a7469d6312a2c" ] || \
   [ "$GIT_COMMIT" = "52095cc79958f4d3f1b87916a80ae9a1e12345b2" ]; then
    export GIT_AUTHOR_NAME="autofixes"
    export GIT_AUTHOR_EMAIL="autofixes@mail.com"
    export GIT_COMMITTER_NAME="autofixes"
    export GIT_COMMITTER_EMAIL="autofixes@mail.com"
fi
' -- --all
