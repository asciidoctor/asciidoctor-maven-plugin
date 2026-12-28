# Classes

Read this document before you add a class or a method.

## Each class has a short Javadoc

Each class has a Javadoc at class level that explains only its responsibility, in one or two sentences.
Do not explain how the class works, or give usage examples.

Add these tags:

- `@author`: the GitHub user name of the person who creates the class.
- `@since`: the version of the first release that contains the class, without `-SNAPSHOT`.

```java
/**
 * Finds the resources to copy, and applies the default excludes.
 *
 * @author abelsromero
 * @since 4.0.0
 */
public class ResourcesResolver {
```

## A class receives only what it needs

- If a class needs to start an action, give it an object with a clear type and call its method.
  Use lambdas and functional interfaces, for example `Runnable`, only when necessary: for example, when the object would be the mojo.
- If two or more classes need the same group of values, make a `record` for that group.
- Do not give a class the mojo, or an object that contains all the parameters.
  The mojo is only input data: never modify its values.
  Make a copy or a transformation of a value before you pass it to a different class.
- If a method needs a value that its class does not have, do not make the method `static` and ask each caller for the value.
  Give the value to the class in its constructor.

A unit test shows if this is correct: if the test of a class needs a mojo or a `MavenProject`, the class receives too much.

## Each public method has one clear task

Do not overload a method name for different inputs and results.

## Keep the visibility low

Do not make a method `public` because a class in a different package needs it.
[Give that class only what it needs](#a-class-receives-only-what-it-needs).

## Do not duplicate logic

If two classes need the same logic, put it in one place and call it from both.
If the logic is duplicated, a change in only one of the copies causes different results.
