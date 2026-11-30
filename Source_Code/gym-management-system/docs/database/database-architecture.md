# Database Architecture

The modular monolith uses one MySQL database named `gym_db`. `gym-api` connects directly to a local or Aiven MySQL instance configured through Spring datasource environment variables or the ignored local secrets file.

Every business module uses the same datasource. Table and repository ownership still follows module boundaries: a module should access another module's data through that module's application API rather than taking ownership of its repositories.

Primary business entities use `java.util.UUID` unless a domain requirement justifies another identifier. The local skeleton uses Hibernate `ddl-auto: update`; production should move to explicit versioned migrations before deployment.
