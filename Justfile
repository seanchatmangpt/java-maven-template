build:
    mvnd compile -Dmaven.compiler.fork=false

test:
    mvnd test -Dmaven.compiler.fork=false

build-release:
    mvnd package -Dmaven.compiler.fork=false

clean:
    mvnd clean

ci: build test
