package vn.chacademy.academic.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.chacademy.academic.dto.*;
import vn.chacademy.academic.entity.*;
import vn.chacademy.academic.repository.*;
import vn.chacademy.common.exception.BadRequestException;
import vn.chacademy.common.exception.ResourceNotFoundException;
import vn.chacademy.course.entity.Course;
import vn.chacademy.course.repository.CourseRepository;
import vn.chacademy.chat.service.ClassChatService;
import vn.chacademy.student.entity.Student;
import vn.chacademy.student.repository.StudentRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AcademicService {

    private final ClassRepository classRepository;
    private final ClassScheduleRepository classScheduleRepository;
    private final ClassSessionRepository classSessionRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final TeacherRepository teacherRepository;
    private final CourseRepository courseRepository;
    private final StudentRepository studentRepository;
    private final vn.chacademy.identity.repository.UserRepository userRepository;
    private final vn.chacademy.identity.repository.RoleRepository roleRepository;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    private final vn.chacademy.common.service.EmailService emailService;
    private final ClassChatService classChatService;

    private static final Set<String> VALID_CLASS_STATUSES = Set.of("PLANNING", "OPEN_FOR_ENROLLMENT", "IN_PROGRESS", "COMPLETED", "CANCELLED");

    // ==========================================
    // TEACHERS
    // ==========================================

    @Transactional(readOnly = true)
    public List<TeacherDto> getAllTeachers() {
        return teacherRepository.findAll().stream()
                .map(TeacherDto::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TeacherDto> getActiveTeachers() {
        return teacherRepository.findByStatus("ACTIVE").stream()
                .map(TeacherDto::fromEntity)
                .toList();
    }

    @Transactional
    public TeacherDto createTeacher(CreateTeacherRequest request) {
        String cleanCode = request.getTeacherCode().trim().toUpperCase();
        if (teacherRepository.existsByTeacherCode(cleanCode)) {
            throw new BadRequestException("Mã giáo viên '" + cleanCode + "' đã tồn tại trên hệ thống");
        }

        vn.chacademy.identity.entity.User teacherUser = null;
        String rawEmail = request.getEmail() != null && !request.getEmail().isBlank() ? request.getEmail().trim().toLowerCase() : null;
        
        if (rawEmail != null) {
            if (userRepository.existsByEmail(rawEmail)) {
                teacherUser = userRepository.findByEmail(rawEmail).orElse(null);
            } else {
                String username = "gv." + cleanCode.toLowerCase().replace(" ", "");
                if (userRepository.existsByUsername(username)) {
                    username = rawEmail.split("@")[0];
                }

                vn.chacademy.identity.entity.Role teacherRole = roleRepository.findById("TEACHER").orElse(null);
                java.util.Set<vn.chacademy.identity.entity.Role> roles = new java.util.HashSet<>();
                if (teacherRole != null) {
                    roles.add(teacherRole);
                }

                String defaultPassword = "Teacher@123456";
                vn.chacademy.identity.entity.User newUser = new vn.chacademy.identity.entity.User();
                newUser.setUsername(username);
                newUser.setEmail(rawEmail);
                newUser.setFullName(request.getFullName().trim());
                newUser.setPhone(request.getPhone() != null ? request.getPhone().trim() : null);
                newUser.setPasswordHash(passwordEncoder.encode(defaultPassword));
                newUser.setStatus("ACTIVE");
                newUser.setRoles(roles);

                teacherUser = userRepository.save(newUser);
            }
        }

        Teacher teacher = Teacher.builder()
                .teacherCode(cleanCode)
                .user(teacherUser)
                .fullName(request.getFullName().trim())
                .email(rawEmail)
                .phone(request.getPhone() != null && !request.getPhone().isBlank() ? request.getPhone().trim() : null)
                .specialization(request.getSpecialization())
                .bio(request.getBio())
                .status("ACTIVE")
                .build();

        Teacher saved = teacherRepository.save(teacher);
        return TeacherDto.fromEntity(saved);
    }

    @Transactional
    public vn.chacademy.student.dto.AccountProvisionResponse provisionTeacherAccount(Long teacherId, String customPassword) {
        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy giảng viên với ID: " + teacherId));

        vn.chacademy.identity.entity.User user = teacher.getUser();
        String plainPassword;
        boolean isNew = false;
        boolean emailSent = false;

        if (user == null) {
            isNew = true;
            String username = "gv." + teacher.getTeacherCode().trim().toLowerCase().replace(" ", "");
            if (userRepository.existsByUsername(username)) {
                username = teacher.getEmail() != null && !teacher.getEmail().isBlank()
                        ? teacher.getEmail().trim().toLowerCase()
                        : username + "_" + (System.currentTimeMillis() % 1000);
            }

            plainPassword = (customPassword != null && !customPassword.isBlank())
                    ? customPassword.trim()
                    : "Gv@" + (1000 + (int) (Math.random() * 9000));

            vn.chacademy.identity.entity.Role teacherRole = roleRepository.findById("TEACHER")
                    .orElseGet(() -> roleRepository.save(new vn.chacademy.identity.entity.Role("TEACHER", "Giảng viên", "Tài khoản giảng viên")));

            user = new vn.chacademy.identity.entity.User();
            user.setUsername(username);
            user.setFullName(teacher.getFullName());
            user.setEmail(teacher.getEmail());
            user.setPhone(teacher.getPhone());
            user.setPasswordHash(passwordEncoder.encode(plainPassword));
            user.setStatus("ACTIVE");
            user.setMustChangePassword(true);
            user.setRoles(Set.of(teacherRole));

            user = userRepository.save(user);
            teacher.setUser(user);
            teacherRepository.save(teacher);
        } else {
            plainPassword = (customPassword != null && !customPassword.isBlank())
                    ? customPassword.trim()
                    : "Gv@" + (1000 + (int) (Math.random() * 9000));
            user.setPasswordHash(passwordEncoder.encode(plainPassword));
            user.setMustChangePassword(true);
            userRepository.save(user);
        }

        if (teacher.getEmail() != null && !teacher.getEmail().isBlank()) {
            emailSent = emailService.sendAccountCredentialsEmail(
                    teacher.getEmail(),
                    teacher.getFullName(),
                    user.getUsername(),
                    plainPassword
            );
        }

        return vn.chacademy.student.dto.AccountProvisionResponse.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .plainPassword(plainPassword)
                .isNewAccount(isNew)
                .emailSent(emailSent)
                .message(isNew ? "Đã tạo tài khoản giảng viên mới" : "Đã đặt lại mật khẩu tài khoản giảng viên")
                .build();
    }

    // ==========================================
    // CLASSES
    // ==========================================

    @Transactional(readOnly = true)
    public Page<ClassDto> searchClasses(String keyword, String status, Long courseId, Long teacherId, Pageable pageable) {
        String cleanKeyword = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        String cleanStatus = (status != null && !status.trim().isEmpty()) ? status.trim().toUpperCase() : null;

        return classRepository.searchClasses(cleanKeyword, cleanStatus, courseId, teacherId, pageable)
                .map(c -> {
                    int enrolled = (int) enrollmentRepository.countByClassEntityIdAndStatus(c.getId(), "ENROLLED");
                    return ClassDto.fromEntity(c, enrolled);
                });
    }

    @Transactional(readOnly = true)
    public ClassDto getClassById(Long id) {
        ClassEntity c = classRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lớp học với ID: " + id));
        int enrolled = (int) enrollmentRepository.countByClassEntityIdAndStatus(c.getId(), "ENROLLED");
        return ClassDto.fromEntity(c, enrolled);
    }

    @Transactional
    public ClassDto createClass(CreateClassRequest request) {
        String cleanCode = request.getCode().trim().toUpperCase();
        if (classRepository.existsByCode(cleanCode)) {
            throw new BadRequestException("Mã lớp học '" + cleanCode + "' đã tồn tại trên hệ thống");
        }

        Course course = courseRepository.findById(request.getCourseId())
                .orElseThrow(() -> new BadRequestException("Không tìm thấy khóa học với ID: " + request.getCourseId()));

        Teacher teacher = null;
        if (request.getPrimaryTeacherId() != null) {
            teacher = teacherRepository.findById(request.getPrimaryTeacherId())
                    .orElseThrow(() -> new BadRequestException("Không tìm thấy giáo viên với ID: " + request.getPrimaryTeacherId()));
        }

        if (request.getEndDate() != null && request.getEndDate().isBefore(request.getStartDate())) {
            throw new BadRequestException("Ngày kết thúc không được trước ngày bắt đầu");
        }

        // Validate schedule conflicts
        if (request.getSchedules() != null && !request.getSchedules().isEmpty()) {
            validateScheduleConflicts(request.getSchedules(), teacher != null ? teacher.getId() : null, null);
        }

        String status = request.getStatus() != null ? request.getStatus().toUpperCase() : "PLANNING";
        if (!VALID_CLASS_STATUSES.contains(status)) {
            throw new BadRequestException("Trạng thái lớp học không hợp lệ: " + status);
        }

        ClassEntity classEntity = ClassEntity.builder()
                .code(cleanCode)
                .name(request.getName().trim())
                .course(course)
                .primaryTeacher(teacher)
                .maxCapacity(request.getMaxCapacity() != null ? request.getMaxCapacity() : 15)
                .room(request.getRoom())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .status(status)
                .build();

        ClassEntity saved = classRepository.save(classEntity);

        // Save schedules
        if (request.getSchedules() != null && !request.getSchedules().isEmpty()) {
            List<ClassSchedule> schedules = new ArrayList<>();
            for (ScheduleSlotRequest slot : request.getSchedules()) {
                if (!slot.getStartTime().isBefore(slot.getEndTime())) {
                    throw new BadRequestException("Giờ bắt đầu (" + slot.getStartTime() + ") phải trước giờ kết thúc (" + slot.getEndTime() + ")");
                }
                ClassSchedule s = ClassSchedule.builder()
                        .classEntity(saved)
                        .dayOfWeek(slot.getDayOfWeek())
                        .startTime(slot.getStartTime())
                        .endTime(slot.getEndTime())
                        .room(slot.getRoom() != null ? slot.getRoom() : saved.getRoom())
                        .build();
                schedules.add(s);
            }
            classScheduleRepository.saveAll(schedules);
            saved.setSchedules(schedules);

            // Auto-generate sessions if endDate is present
            if (saved.getEndDate() != null) {
                generateSessionsForClass(saved, schedules);
            }
        }

        return ClassDto.fromEntity(saved, 0);
    }

    private void validateScheduleConflicts(List<ScheduleSlotRequest> slots, Long teacherId, Long excludeClassId) {
        for (ScheduleSlotRequest slot : slots) {
            // Check teacher conflict
            if (teacherId != null) {
                List<ClassSchedule> teacherConflicts = classScheduleRepository.findTeacherRecurringConflicts(
                        teacherId, slot.getDayOfWeek(), slot.getStartTime(), slot.getEndTime(), excludeClassId
                );
                if (!teacherConflicts.isEmpty()) {
                    ClassSchedule conflict = teacherConflicts.get(0);
                    throw new BadRequestException("Xung đột lịch giáo viên: Giáo viên đã có lịch dạy lớp '" +
                            conflict.getClassEntity().getName() + "' vào Thứ " + (slot.getDayOfWeek() == 7 ? "CN" : (slot.getDayOfWeek() + 1)) +
                            " (" + conflict.getStartTime() + " - " + conflict.getEndTime() + ")");
                }
            }

            // Check room conflict
            if (slot.getRoom() != null && !slot.getRoom().isBlank()) {
                List<ClassSchedule> roomConflicts = classScheduleRepository.findRoomRecurringConflicts(
                        slot.getRoom(), slot.getDayOfWeek(), slot.getStartTime(), slot.getEndTime(), excludeClassId
                );
                if (!roomConflicts.isEmpty()) {
                    ClassSchedule conflict = roomConflicts.get(0);
                    throw new BadRequestException("Xung đột phòng học: Phòng '" + slot.getRoom() + "' đã được xếp cho lớp '" +
                            conflict.getClassEntity().getName() + "' vào Thứ " + (slot.getDayOfWeek() == 7 ? "CN" : (slot.getDayOfWeek() + 1)) +
                            " (" + conflict.getStartTime() + " - " + conflict.getEndTime() + ")");
                }
            }
        }
    }

    private void generateSessionsForClass(ClassEntity classEntity, List<ClassSchedule> schedules) {
        List<ClassSession> sessions = new ArrayList<>();
        LocalDate curr = classEntity.getStartDate();
        LocalDate end = classEntity.getEndDate();

        while (!curr.isAfter(end)) {
            // DayOfWeek: 1: Monday, ..., 7: Sunday
            int dow = curr.getDayOfWeek().getValue();
            for (ClassSchedule sch : schedules) {
                if (sch.getDayOfWeek() == dow) {
                    ClassSession session = ClassSession.builder()
                            .classEntity(classEntity)
                            .teacher(classEntity.getPrimaryTeacher())
                            .sessionDate(curr)
                            .startTime(sch.getStartTime())
                            .endTime(sch.getEndTime())
                            .room(sch.getRoom())
                            .status("SCHEDULED")
                            .topic("Buổi học ngày " + curr)
                            .build();
                    sessions.add(session);
                }
            }
            curr = curr.plusDays(1);
        }
        if (!sessions.isEmpty()) {
            classSessionRepository.saveAll(sessions);
        }
    }

    // ==========================================
    // ENROLLMENTS
    // ==========================================

    @Transactional(readOnly = true)
    public List<EnrollmentDto> getEnrollmentsByClassId(Long classId) {
        return enrollmentRepository.findByClassEntityIdOrderByCreatedAtDesc(classId).stream()
                .map(EnrollmentDto::fromEntity)
                .toList();
    }

    @Transactional
    public EnrollmentDto enrollStudent(CreateEnrollmentRequest request) {
        ClassEntity classEntity = classRepository.findById(request.getClassId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lớp học với ID: " + request.getClassId()));

        Student student = studentRepository.findById(request.getStudentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy học viên với ID: " + request.getStudentId()));

        // Check duplicate enrollment
        if (enrollmentRepository.existsByClassEntityIdAndStudentId(request.getClassId(), request.getStudentId())) {
            throw new BadRequestException("Học viên '" + student.getFullName() + "' đã được ghi danh vào lớp '" + classEntity.getName() + "'");
        }

        // Capacity check
        long currentEnrolled = enrollmentRepository.countByClassEntityIdAndStatus(classEntity.getId(), "ENROLLED");
        if (currentEnrolled >= classEntity.getMaxCapacity()) {
            throw new BadRequestException("Lớp học đã đạt sĩ số tối đa (" + classEntity.getMaxCapacity() + " học viên). Không thể ghi danh thêm!");
        }

        BigDecimal appliedFee = request.getAppliedTuitionFee() != null
                ? request.getAppliedTuitionFee()
                : classEntity.getCourse().getDefaultTuitionFee();

        BigDecimal discount = request.getDiscountAmount() != null
                ? request.getDiscountAmount()
                : BigDecimal.ZERO;

        BigDecimal finalFee = appliedFee.subtract(discount);
        if (finalFee.compareTo(BigDecimal.ZERO) < 0) {
            finalFee = BigDecimal.ZERO;
        }

        Enrollment enrollment = Enrollment.builder()
                .classEntity(classEntity)
                .student(student)
                .enrollmentDate(request.getEnrollmentDate() != null ? request.getEnrollmentDate() : LocalDate.now())
                .appliedTuitionFee(appliedFee)
                .discountAmount(discount)
                .finalFee(finalFee)
                .status("ENROLLED")
                .notes(request.getNotes())
                .build();

        Enrollment saved = enrollmentRepository.save(enrollment);
        classChatService.syncClassGroup(classEntity.getId());
        return EnrollmentDto.fromEntity(saved);
    }

    @Transactional
    public EnrollmentDto dropEnrollment(Long enrollmentId, String reason) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông tin ghi danh ID: " + enrollmentId));

        enrollment.setStatus("DROPPED");
        if (reason != null && !reason.isBlank()) {
            enrollment.setNotes((enrollment.getNotes() != null ? enrollment.getNotes() + "; " : "") + "Lý do hủy/thôi học: " + reason);
        }
        Enrollment saved = enrollmentRepository.save(enrollment);

        // Tự động thu hồi quyền tham gia nhóm chat lớp cũ
        classChatService.syncClassGroup(enrollment.getClassEntity().getId());

        return EnrollmentDto.fromEntity(saved);
    }

    @Transactional
    public EnrollmentDto transferStudentClass(Long studentId, Long oldClassId, Long newClassId, String reason) {
        Enrollment oldEnrollment = enrollmentRepository.findByClassEntityIdOrderByCreatedAtDesc(oldClassId).stream()
                .filter(e -> e.getStudent().getId().equals(studentId) && "ENROLLED".equalsIgnoreCase(e.getStatus()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Học viên không có ghi danh đang hoạt động tại lớp cũ để chuyển"));

        ClassEntity newClass = classRepository.findById(newClassId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lớp học mới ID: " + newClassId));

        if (enrollmentRepository.existsByClassEntityIdAndStudentId(newClassId, studentId)) {
            throw new BadRequestException("Học viên đã tồn tại trong danh sách lớp mới");
        }

        long currentEnrolled = enrollmentRepository.countByClassEntityIdAndStatus(newClassId, "ENROLLED");
        if (currentEnrolled >= newClass.getMaxCapacity()) {
            throw new BadRequestException("Lớp học mới đã đạt sĩ số tối đa (" + newClass.getMaxCapacity() + "). Không thể chuyển lớp!");
        }

        // 1. Chuyển trạng thái lớp cũ sang DROPPED
        oldEnrollment.setStatus("DROPPED");
        oldEnrollment.setNotes((oldEnrollment.getNotes() != null ? oldEnrollment.getNotes() + "; " : "") + "Chuyển sang lớp " + newClass.getName() + ": " + (reason != null ? reason : ""));
        enrollmentRepository.save(oldEnrollment);

        // 2. Tạo ghi danh lớp mới
        Enrollment newEnrollment = Enrollment.builder()
                .classEntity(newClass)
                .student(oldEnrollment.getStudent())
                .enrollmentDate(LocalDate.now())
                .appliedTuitionFee(oldEnrollment.getAppliedTuitionFee())
                .discountAmount(oldEnrollment.getDiscountAmount())
                .finalFee(oldEnrollment.getFinalFee())
                .status("ENROLLED")
                .notes("Chuyển từ lớp " + oldEnrollment.getClassEntity().getName())
                .build();
        Enrollment saved = enrollmentRepository.save(newEnrollment);

        // 3. Tự động thu hồi quyền nhóm cũ và cấp quyền nhóm mới
        classChatService.syncClassGroup(oldClassId);
        classChatService.syncClassGroup(newClassId);

        return EnrollmentDto.fromEntity(saved);
    }
}
