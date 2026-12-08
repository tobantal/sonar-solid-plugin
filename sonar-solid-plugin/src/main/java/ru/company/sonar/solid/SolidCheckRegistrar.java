package ru.company.sonar.solid;

import java.util.Collections;
import org.sonar.plugins.java.api.CheckRegistrar;

public class SolidCheckRegistrar implements CheckRegistrar {

    @Override
    public void register(RegistrarContext registrarContext) {
        registrarContext.registerClassesForRepository(
                SolidRulesDefinition.REPOSITORY_KEY,
                SolidRulesDefinition.checkClasses(),
                Collections.emptyList());
    }
}
