package com.fluxora.enums.converter;

import com.fluxora.enums.TaskReminderType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class TaskReminderTypeConverter implements AttributeConverter<TaskReminderType, String> {

    @Override
    public String convertToDatabaseColumn(TaskReminderType attribute) {
        if (attribute == null) {
            return null;
        }

        return switch (attribute) {
            case AT_DUE_TIME -> "AT_DUE_TIME";
            case FIFTEEN_MINUTES -> "15_MINUTES";
            case THIRTY_MINUTES -> "30_MINUTES";
            case ONE_HOUR -> "1_HOUR";
            case TWO_HOURS -> "2_HOURS";
            case ONE_DAY -> "1_DAY";
            case TWO_DAYS -> "2_DAYS";
            case ONE_WEEK -> "1_WEEK";
        };
    }

    @Override
    public TaskReminderType convertToEntityAttribute(String dbData) {
        if (dbData == null) {
            return null;
        }

        return switch (dbData) {
            case "AT_DUE_TIME" -> TaskReminderType.AT_DUE_TIME;
            case "15_MINUTES" -> TaskReminderType.FIFTEEN_MINUTES;
            case "30_MINUTES" -> TaskReminderType.THIRTY_MINUTES;
            case "1_HOUR" -> TaskReminderType.ONE_HOUR;
            case "2_HOURS" -> TaskReminderType.TWO_HOURS;
            case "1_DAY" -> TaskReminderType.ONE_DAY;
            case "2_DAYS" -> TaskReminderType.TWO_DAYS;
            case "1_WEEK" -> TaskReminderType.ONE_WEEK;
            default -> throw new IllegalArgumentException("Unknown task reminder type: " + dbData);
        };
    }
}
