package com.vmp.agw.utils;
import java.util.List;
public class StringUtils {
    public String getReplacedString(String obj,String target){
        return obj.replace(String.valueOf(target),"");
    }
    /**
     * 判断字符串是否不在字符串列表中（使用 Java 8 Stream）。
     *
     * @param str  要检查的字符串。
     * @param list 字符串列表。
     * @return 如果字符串不在列表中，则返回 true；否则返回 false。
     */
    public static boolean isNotInListStream(String str, List<String> list) {
        if (str == null || list == null) {
            return true;
        }
        return list.stream().noneMatch(str::equals);
    }
    /**
     * 判断字符串是否在字符串列表中。
     *
     * @param str  要检查的字符串。
     * @param list 字符串列表。
     * @return 如果字符串在列表中，则返回 true；否则返回 false。
     */
    public static boolean isInList(String str, List<String> list) {
        if (str == null || list == null) {
            return false; // 或者根据你的需求抛出异常
        }
        return list.contains(str);
    }
}
