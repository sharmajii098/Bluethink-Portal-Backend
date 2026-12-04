package EmployeeManagementSystem.config;

import org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy;
import org.hibernate.boot.model.naming.Identifier;
import org.hibernate.engine.jdbc.env.spi.JdbcEnvironment;

import java.util.Locale;
import java.util.Set;

public class OracleReservedWordPhysicalNamingStrategy extends CamelCaseToUnderscoresNamingStrategy {

    private static final Set<String> ORACLE_RESERVED_COLUMNS = Set.of("date", "level", "comment");

    @Override
    public Identifier toPhysicalColumnName(Identifier logicalName, JdbcEnvironment jdbcEnvironment) {
        Identifier physicalName = super.toPhysicalColumnName(logicalName, jdbcEnvironment);
        if (physicalName == null) {
            return null;
        }

        if (ORACLE_RESERVED_COLUMNS.contains(physicalName.getText().toLowerCase(Locale.ROOT))) {
            return Identifier.toIdentifier(physicalName.getText() + "_", physicalName.isQuoted());
        }
        return physicalName;
    }
}
