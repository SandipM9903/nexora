# Java Generics and Wildcards

## 1. What are Generics?

Generics let a class, interface, or method work with different reference
types while keeping compile-time type safety.

Imagine a reusable box. Sometimes it should hold a `String`, sometimes
an `Integer`, and sometimes an `Employee`. Instead of writing a separate
box class for every type, we can write one generic class.

The key idea:

> A generic type uses a type parameter as a placeholder. The actual type
> is supplied when the generic type is used.

## 2. The problem without Generics

Consider this class:

``` java
class Box {
    private Object value;

    public void setValue(Object value) {
        this.value = value;
    }

    public Object getValue() {
        return value;
    }
}
```

Because `Object` is the superclass of Java reference types, this box can
hold many different kinds of objects:

``` java
Box box = new Box();
box.setValue("Sandip");

Object result = box.getValue();
String name = (String) result;
```

The cast is required because the compiler only knows that `getValue()`
returns `Object`.

There is also a type-safety problem:

``` java
Box box = new Box();
box.setValue(100);

String name = (String) box.getValue(); // Compiles, but fails at runtime
```

This throws `ClassCastException` because the stored object is an
`Integer`, not a `String`.

## 3. A generic class

We can improve the class by introducing a type parameter:

``` java
class Box<T> {
    private T value;

    public void setValue(T value) {
        this.value = value;
    }

    public T getValue() {
        return value;
    }
}
```

`T` is a type parameter. It is a placeholder for a type that will be
supplied when the class is used.

For example:

``` java
Box<String> stringBox = new Box<>();
stringBox.setValue("Sandip");

String name = stringBox.getValue(); // No cast required
```

For this use of `Box<String>`, the compiler treats the `T` positions as
`String`. Conceptually, the methods have these types:

``` java
public void setValue(String value) { ... }
public String getValue() { ... }
```

The same generic class can be used with other types:

``` java
Box<Integer> integerBox = new Box<>();
integerBox.setValue(100);
Integer number = integerBox.getValue();

Box<Double> doubleBox = new Box<>();
doubleBox.setValue(99.5);
```

This gives us reuse and compile-time type safety.

### Important terms

  -----------------------------------------------------------------------
  Term                    Meaning                 Example
  ----------------------- ----------------------- -----------------------
  Generic class           A class declared with a `class Box<T>`
                          type parameter          

  Type parameter          The placeholder         `T`
                          declared by the generic 
                          class                   

  Type argument           The actual type         `Box<String>` uses
                          supplied when using it  `String`

  Generic type            A type that has type    `Box<T>`, `List<E>`
                          parameters              
  -----------------------------------------------------------------------

Common type-parameter naming conventions:

-   `T`: Type
-   `E`: Element
-   `K`: Key
-   `V`: Value
-   `N`: Number

These letters are conventions, not Java keywords. You can choose other
valid names.

## 4. Generics in Java collections and Spring

Generics appear throughout everyday Java development.

``` java
List<String> names = new ArrayList<>();
names.add("Sandip");
names.add("Rahul");
```

`List<String>` means this list is intended to contain `String` values.
Adding an integer is rejected by the compiler:

``` java
names.add(100); // Compile-time error
```

Other examples:

``` java
Optional<User> user = userRepository.findById(1L);

ResponseEntity<User> response;

Map<Long, String> employeeNames = new HashMap<>();
```

`ResponseEntity<User>` means the response entity's body is typed as
`User`. It does not mean the HTTP status is a `User`, and it does not
automatically create a `User`.

A simplified conceptual version of a generic response wrapper might look
like:

``` java
class ResponseWrapper<T> {
    private T body;

    public T getBody() {
        return body;
    }

    public void setBody(T body) {
        this.body = body;
    }
}
```

Spring's actual `ResponseEntity` has more functionality, including
status and headers, but the generic type idea is similar.

## 5. Diamond operator (`<>`)

The diamond operator is used when creating an instance of a generic
class and the compiler can infer the type argument from context.

Without the diamond operator:

``` java
List<String> names = new ArrayList<String>();
```

With the diamond operator:

``` java
List<String> names = new ArrayList<>();
```

The compiler infers that the new `ArrayList` is an `ArrayList<String>`
from the left-hand side.

The diamond operator was introduced in Java 7 to reduce repeated type
information.

Do not confuse these two uses:

-   `Box<T>` declares or uses a generic type parameter.
-   `new ArrayList<>()` uses the diamond operator for type inference
    during object creation.

## 6. What is a wildcard (`?`)?

A wildcard is written as `?` and represents an unknown type argument.

``` java
List<?> values;
```

This means `values` can refer to a list whose element type is some type,
but the exact type is not known at this point.

For example:

``` java
List<String> names = List.of("Sandip", "Rahul");
List<Integer> numbers = List.of(10, 20, 30);

printList(names);
printList(numbers);
```

A method that accepts either list can be written as:

``` java
static void printList(List<?> list) {
    for (Object value : list) {
        System.out.println(value);
    }
}
```

`List<?>` is useful when a method needs to work with lists of many
possible element types and does not need to know the exact element type.

### Why can we read as `Object`?

Every reference-type value in a Java collection can be treated as an
`Object`, so this is safe:

``` java
Object value = list.get(0);
```

### Why can't we add an arbitrary value?

Consider:

``` java
static void addSomething(List<?> list) {
    // list.add("Sandip"); // Compile-time error
    // list.add(100);      // Compile-time error
}
```

The list might actually be a `List<String>`, a `List<Integer>`, or
another list type. The compiler cannot safely allow an arbitrary value
to be added.

The one value that can be added to a `List<?>` is `null`, because `null`
can represent any reference type. In normal application code, adding
`null` is often undesirable and may be disallowed by the collection
implementation.

## 7. `List<?>` is not the same as `List<Object>`

This is a very important distinction.

``` java
List<?> unknownList = new ArrayList<String>(); // Valid

// List<Object> objectList = new ArrayList<String>(); // Compile-time error
```

`List<Object>` means a list whose element type is specifically `Object`.

`List<?>` means a list of some unknown element type. It can refer to a
`List<String>`, `List<Integer>`, `List<Employee>`, and so on.

Java generic types are invariant. Even though `String` is a subtype of
`Object`, `List<String>` is not a subtype of `List<Object>`.

## 8. The three wildcard forms

There are three main wildcard forms:

  Form              Meaning
  ----------------- ---------------------------------------------------
  `<?>`             Any unknown type
  `<? extends T>`   An unknown type that is `T` or a subtype of `T`
  `<? super T>`     An unknown type that is `T` or a supertype of `T`

The two bounded forms are useful when a method needs a relationship
between the unknown type and a known type.

## 9. Unbounded wildcard (`<?>`)

Use `<?>` when the method does not need to know the exact element type.

``` java
static void printValues(List<?> values) {
    for (Object value : values) {
        System.out.println(value);
    }
}
```

Calls:

``` java
printValues(List.of("A", "B"));
printValues(List.of(10, 20));
printValues(List.of(1.5, 2.5));
```

The method can inspect and print values, but it cannot safely add an
arbitrary non-null value.

Typical use: reading, inspecting, or processing values without depending
on their specific type.

## 10. Upper-bounded wildcard (`<? extends T>`)

An upper-bounded wildcard restricts the unknown type to `T` or a subtype
of `T`.

Suppose we have this class hierarchy:

``` java
class Animal {
    public void eat() {
        System.out.println("Animal is eating");
    }
}

class Dog extends Animal {
}

class Cat extends Animal {
}
```

A method can accept lists of `Animal`, `Dog`, or `Cat`:

``` java
static void printAnimals(List<? extends Animal> animals) {
    for (Animal animal : animals) {
        animal.eat();
    }
}
```

Calls:

``` java
List<Animal> animals = List.of(new Animal());
List<Dog> dogs = List.of(new Dog());
List<Cat> cats = List.of(new Cat());

printAnimals(animals);
printAnimals(dogs);
printAnimals(cats);
```

Why is reading safe?

Whatever the actual list type is, each element is an `Animal` or a
subtype of `Animal`. Therefore, each element can safely be assigned to
an `Animal` reference:

``` java
Animal animal = animals.get(0);
```

### Why can't we add a Dog?

``` java
static void addDog(List<? extends Animal> animals) {
    // animals.add(new Dog()); // Compile-time error
}
```

The actual list could be a `List<Cat>`. Adding a `Dog` to that list
would break type safety.

With an upper-bounded wildcard, you can safely read elements as the
upper bound, but you generally cannot add non-null values. `null` is
still permitted by the type system.

### Practical example with numbers

`Integer`, `Double`, and `Long` all extend `Number`.

``` java
static double calculateSum(List<? extends Number> numbers) {
    double sum = 0;

    for (Number number : numbers) {
        sum += number.doubleValue();
    }

    return sum;
}
```

Usage:

``` java
List<Integer> integers = List.of(10, 20, 30);
List<Double> decimals = List.of(10.5, 20.5);

System.out.println(calculateSum(integers));
System.out.println(calculateSum(decimals));
```

This is useful when a method needs to read values from collections of
different subtypes.

## 11. Lower-bounded wildcard (`<? super T>`)

A lower-bounded wildcard accepts `T` or one of its supertypes.

Using the earlier `Animal` and `Dog` classes:

``` java
static void addDogs(List<? super Dog> destination) {
    destination.add(new Dog());
}
```

These calls are valid:

``` java
List<Dog> dogs = new ArrayList<>();
List<Animal> animals = new ArrayList<>();
List<Object> objects = new ArrayList<>();

addDogs(dogs);
addDogs(animals);
addDogs(objects);
```

Why are they valid?

A `Dog` can safely be stored in a `List<Dog>`, a `List<Animal>`, or a
`List<Object>`.

This is not valid:

``` java
List<Cat> cats = new ArrayList<>();
// addDogs(cats); // Compile-time error
```

A `Cat` list is not a list of `Dog` or one of Dog's supertypes.

### What can we read from `List<? super Dog>`?

``` java
static void addAndRead(List<? super Dog> destination) {
    destination.add(new Dog());

    Object value = destination.get(0);
}
```

Adding a `Dog` is safe. Reading an element as `Dog` is not guaranteed to
be safe because the actual list could be a `List<Animal>` or
`List<Object>`, and it could contain other kinds of values. The safe
general read type is `Object`.

## 12. PECS: Producer Extends, Consumer Super

PECS is a useful rule of thumb for choosing a wildcard:

-   **Producer Extends:** If a structure provides values to your code,
    consider `? extends T`.
-   **Consumer Super:** If your code puts values into a structure,
    consider `? super T`.

Example of a producer:

``` java
static double sum(List<? extends Number> numbers) {
    double result = 0;

    for (Number number : numbers) {
        result += number.doubleValue();
    }

    return result;
}
```

The list produces numbers for the method to read.

Example of a consumer:

``` java
static void addIntegers(List<? super Integer> destination) {
    destination.add(10);
    destination.add(20);
}
```

The method puts integers into the destination list.

PECS is a guideline, not a rule that every method must use a wildcard.
If a method both reads and writes values of one exact type, a normal
type parameter may be more appropriate.

## 13. Compare the wildcard forms

  --------------------------------------------------------------------------------
  Type                       What it accepts   Safe general read Can add
                                               type              
  -------------------------- ----------------- ----------------- -----------------
  `List<?>`                  A list of any     `Object`          No non-null value
                             reference type                      

  `List<? extends Animal>`   Animal or a       `Animal`          No non-null value
                             subtype list                        

  `List<? super Dog>`        Dog or a          `Object`          `Dog` and its
                             supertype list                      subtypes
  --------------------------------------------------------------------------------

The table describes what the compiler can guarantee for all possible
actual types. It does not mean every possible read or write is
impossible in every situation.

## 14. Generic method versus wildcard

These concepts are related, but they are not identical.

A generic method declares its own type parameter:

``` java
static <T> void printOne(T value) {
    System.out.println(value);
}
```

The `<T>` before the return type declares the method's type parameter.

A wildcard is used as part of a parameterized type:

``` java
static void printAll(List<?> values) {
    for (Object value : values) {
        System.out.println(value);
    }
}
```

Use a generic method when the method needs to refer to a type parameter
in multiple places or express a relationship between types.

Use a wildcard when you only need to accept a parameterized type with an
unknown or bounded type argument.

For example, this generic method expresses that the input and return
types are the same:

``` java
static <T> T identity(T value) {
    return value;
}
```

A wildcard does not declare a named type parameter that can be reused
elsewhere in the method signature.

## 15. Common mistakes to avoid

### Mistake 1: Thinking `List<Integer>` is a `List<Number>`

``` java
// List<Number> values = new ArrayList<Integer>(); // Invalid
```

Generic types are invariant. Use `List<? extends Number>` when you need
to accept lists of different `Number` subtypes for reading.

### Mistake 2: Adding to an upper-bounded list

``` java
static void addNumber(List<? extends Number> values) {
    // values.add(10); // Invalid
}
```

The actual list might be a `List<Double>`.

### Mistake 3: Reading a lower-bounded list as the bound

``` java
static void readDogs(List<? super Dog> values) {
    // Dog dog = values.get(0); // Invalid
    Object value = values.get(0); // Valid
}
```

The actual list could be a `List<Object>`.

### Mistake 4: Confusing wildcard and diamond syntax

-   `List<?>` is a wildcard: the element type is unknown.
-   `new ArrayList<>()` uses the diamond operator: the compiler infers
    the type argument.
-   `class Box<T>` declares a type parameter.

## 16. Complete example to practise

The following program demonstrates all three wildcard forms:

``` java
import java.util.ArrayList;
import java.util.List;

class Animal {
    public void sound() {
        System.out.println("Animal sound");
    }
}

class Dog extends Animal {
    @Override
    public void sound() {
        System.out.println("Woof");
    }
}

public class Main {

    // Unbounded wildcard: accepts a list of any type.
    static void printList(List<?> list) {
        for (Object item : list) {
            System.out.println(item);
        }
    }

    // Upper bound: reads Animal values or their subtypes.
    static void makeAnimalsSound(List<? extends Animal> animals) {
        for (Animal animal : animals) {
            animal.sound();
        }
    }

    // Lower bound: accepts Dog values.
    static void addDogs(List<? super Dog> destination) {
        destination.add(new Dog());
    }

    public static void main(String[] args) {

        List<String> names = List.of("Sandip", "Rahul");
        printList(names);

        List<Dog> dogs = List.of(new Dog());
        makeAnimalsSound(dogs);

        List<Animal> animals = new ArrayList<>();
        addDogs(animals);

        System.out.println(animals.size());
    }
}
```

## 17. Interview questions and answers

**Q1. What are Generics?**

Generics allow classes, interfaces, and methods to work with different
types while providing compile-time type safety.

**Q2. What is a wildcard in Java?**

A wildcard (`?`) represents an unknown type argument in a parameterized
type.

**Q3. What is an unbounded wildcard?**

`<?>` accepts a parameterized type with any type argument.

**Q4. What is an upper-bounded wildcard?**

`<? extends T>` accepts `T` or a subtype of `T`. It is useful for safely
reading values as `T`.

**Q5. What is a lower-bounded wildcard?**

`<? super T>` accepts `T` or a supertype of `T`. It is useful for safely
adding `T` values.

**Q6. What is PECS?**

Producer Extends, Consumer Super. Use `extends` when reading from a
producer and `super` when writing to a consumer.

**Q7. Can we add elements to `List<?>`?**

Not arbitrary non-null elements. The actual element type is unknown.
`null` is allowed by the type system.

**Q8. What is the difference between `List<Object>` and `List<?>`?**

`List<Object>` is specifically a list of Objects. `List<?>` can refer to
a list of any element type.

**Q9. Is `List<Integer>` assignable to `List<Number>`?**

No. Java generic types are invariant. `List<? extends Number>` can
accept a `List<Integer>`.

**Q10. What is the difference between a type parameter and a wildcard?**

A type parameter such as `T` is a named placeholder that can be reused.
A wildcard `?` represents an unknown type argument.

## 18. Practice exercises

Try solving these without looking at the answers first.

1.  Write a method `printValues(List<?>)` that prints every element.
2.  Write a method that accepts `List<Integer>`, `List<Double>`, and
    `List<Long>` and calculates their sum using
    `List<? extends Number>`.
3.  Write a method `addNumbers(List<? super Integer>)` that adds three
    integer values.
4.  Given `Animal`, `Dog extends Animal`, and `Cat extends Animal`,
    decide whether `List<Dog>` can be passed to
    `List<? extends Animal>`.
5.  Explain why a method receiving `List<? super Dog>` can add a Dog but
    cannot safely assign `get(0)` directly to a Dog variable.
6.  Write a generic method `<T> T identity(T value)` and call it with a
    String and an Integer.

### Exercise answers

1.  Iterate over the list using `Object` as the loop variable.
2.  Use `Number` as the loop variable and call `doubleValue()`.
3.  Add integer values using `destination.add(...)`.
4.  Yes. Dog is a subtype of Animal.
5.  The destination may be a list of Animal or Object, so a retrieved
    element is only guaranteed to be an Object.
6.  Return the supplied value from the method. The compiler infers `T`
    from the argument.

## 19. Final revision sheet

  Concept           Remember
  ----------------- ---------------------------------------------------------
  Generics          Reusable code with compile-time type safety
  `T`               Named type parameter
  `Box<String>`     Actual type argument is String
  `<>`              Diamond operator for type inference during construction
  `<?>`             Unknown type
  `<? extends T>`   T or subtype; useful for reading
  `<? super T>`     T or supertype; useful for adding
  PECS              Producer Extends, Consumer Super

### The simplest way to remember everything

-   Generics: specify the type your reusable class or method works with.
-   Wildcard `?`: the exact type is unknown.
-   `? extends T`: accept T or child types, mainly to read.
-   `? super T`: accept T or parent types, mainly to add.
-   PECS: Producer Extends, Consumer Super.

**Learning recommendation:** Practise the examples by creating a small
Java project and running them. Make sure you can explain why each line
compiles or fails before moving to more advanced topics such as bounded
type parameters, generic interfaces, type erasure, and generic method
inference.
