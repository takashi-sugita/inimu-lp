package com.inimu.mapper;

import com.inimu.entity.Admin;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 認証と初期化のための管理者参照。 */
@Mapper
public interface AdminMapper {
    Admin findByUsername(@Param("username") String username);
    Admin findAnyByUsername(@Param("username") String username);
    long countAll();
    int insert(Admin admin);
}
