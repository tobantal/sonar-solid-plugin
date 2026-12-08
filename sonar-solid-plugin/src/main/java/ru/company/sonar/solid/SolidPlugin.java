package ru.company.sonar.solid;

import org.sonar.api.Plugin;

public class SolidPlugin implements Plugin {

    @Override
    public void define(Context context) {
        context.addExtension(SolidRulesDefinition.class);
        context.addExtension(SolidCheckRegistrar.class);
    }
}
