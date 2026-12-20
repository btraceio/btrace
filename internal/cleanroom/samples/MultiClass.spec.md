# MultiClass

Shows that one probe can cover many classes and methods through regular expressions. Trace every
method whose name starts with `read` in every `java.io` class whose name contains `Input`; on each
call print a line saying a read happened, with the traced class name.
