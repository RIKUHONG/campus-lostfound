package com.lostfound.project.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.lostfound.project.entity.User;
import com.lostfound.project.entity.UserProfile;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.mapper.UserMapper;
import com.lostfound.project.mapper.UserProfileMapper;
import com.lostfound.project.service.UserProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 师生身份档案服务实现
 */
@Service
@RequiredArgsConstructor
public class UserProfileServiceImpl extends ServiceImpl<UserProfileMapper, UserProfile> implements UserProfileService {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Pattern STUDENT_NO_PATTERN = Pattern.compile("^[A-Za-z0-9\\-]{2,30}$");

    private final UserMapper userMapper;

    @Override
    public UserProfile getOrCreateByUserId(Long userId) {
        UserProfile profile = this.getByUserId(userId);
        if (profile != null) {
            return profile;
        }
        profile = new UserProfile();
        profile.setUserId(userId);
        profile.setDeleted(0);
        this.save(profile);
        return profile;
    }

    @Override
    public User getProfileDetail(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new CustomException("用户不存在");
        }
        user.setPassword(null);
        user.setProfile(this.getOrCreateByUserId(userId));
        return user;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public User updateProfileDetail(Long userId, User param) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new CustomException("用户不存在");
        }

        if (StrUtil.isNotBlank(param.getNickname())) {
            user.setNickname(param.getNickname().trim());
        }
        if (param.getEmail() != null) {
            String email = param.getEmail().trim();
            if (StrUtil.isNotBlank(email)) {
                User sameEmail = userMapper.selectByEmail(email);
                if (sameEmail != null && !sameEmail.getId().equals(userId)) {
                    throw new CustomException("邮箱已被其他账号使用");
                }
                user.setEmail(email);
            } else {
                user.setEmail(null);
            }
        }
        if (param.getPhone() != null) {
            String phone = param.getPhone().trim();
            if (StrUtil.isNotBlank(phone)) {
                if (!PHONE_PATTERN.matcher(phone).matches()) {
                    throw new CustomException("手机号格式不正确");
                }
                user.setPhone(phone);
            } else {
                user.setPhone(null);
            }
        }
        if (param.getGender() != null) {
            user.setGender(param.getGender());
        }
        if (param.getAge() != null && param.getAge() >= 0 && param.getAge() <= 150) {
            user.setAge(param.getAge());
        }
        if (param.getBio() != null) {
            user.setBio(param.getBio().trim());
        }
        user.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(user);

        UserProfile profile = param.getProfile();
        if (profile != null) {
            UserProfile entity = this.getOrCreateByUserId(userId);

            if (profile.getStudentNo() != null) {
                String studentNo = profile.getStudentNo().trim();
                if (StrUtil.isNotBlank(studentNo) && !STUDENT_NO_PATTERN.matcher(studentNo).matches()) {
                    throw new CustomException("学号/工号仅支持 2-30 位字母、数字或短横线");
                }
                entity.setStudentNo(StrUtil.blankToDefault(studentNo, null));
            }
            if (profile.getDepartment() != null) {
                String department = profile.getDepartment().trim();
                if (department.length() > 100) {
                    throw new CustomException("院系/部门不能超过 100 字");
                }
                entity.setDepartment(StrUtil.blankToDefault(department, null));
            }
            if (profile.getContactPhone() != null) {
                String contactPhone = profile.getContactPhone().trim();
                if (StrUtil.isNotBlank(contactPhone) && !PHONE_PATTERN.matcher(contactPhone).matches()) {
                    throw new CustomException("联系电话格式不正确");
                }
                entity.setContactPhone(StrUtil.blankToDefault(contactPhone, null));
            }
            if (profile.getAddress() != null) {
                String address = profile.getAddress().trim();
                if (address.length() > 200) {
                    throw new CustomException("领取地址不能超过 200 字");
                }
                entity.setAddress(StrUtil.blankToDefault(address, null));
            }
            entity.setUpdateTime(LocalDateTime.now());
            this.updateById(entity);
        }

        return this.getProfileDetail(userId);
    }

    @Override
    public Map<Long, UserProfile> mapByUserIds(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return this.list(new QueryWrapper<UserProfile>().in("user_id", userIds)).stream()
                .collect(Collectors.toMap(UserProfile::getUserId, Function.identity(), (a, b) -> a));
    }

    private UserProfile getByUserId(Long userId) {
        return this.getOne(new QueryWrapper<UserProfile>().eq("user_id", userId), false);
    }
}
