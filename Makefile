JAVAC ?= javac
JAVA  ?= java
JFLAGS ?=
CLASS_FILES := $(wildcard *.class)

all: MazeSolver.class

clean:
	rm -f *.class
	
test:
	/usr/bin/time -v java MazeSolver 2000 42

build:
	javac MazeSolver.java

correct: all
	for args in "10 7" "100 123" "500 42" "2000 42"; do \
		echo ""; \
		echo "Running: $$args "; \
		$(JAVA) MazeSolver $$args; \
	done