package com.incitus.domain

/**
 * 17 个动作的权威定义(§5.2)。
 *
 * Block 划分:Block1 = #1-4,Block2 = #5-8,Block3 = #9-12,Block4 = #13-17。
 * 换边动作:#2 / #3 / #15 / #16 —— 15s 时 UI 闪烁 + 震动,无语音提示(v2.3 起)。
 */
object Workout {

    const val TOTAL_DURATION_SEC = 785

    val DEFAULT_EXERCISES: List<Exercise> = listOf(
        Exercise(
            id = 1, chineseName = "开合跳", englishName = "Jumping Jacks", blockNo = 1,
            hasSideSwitch = false, audioPrefix = "jumping_jacks",
            category = "徒手", difficulty = 1, equipment = "徒手(0kg)",
            tipText = "双脚同时外展,手臂过头顶击掌"
        ),
        Exercise(
            id = 2, chineseName = "杠铃片光环绕头", englishName = "Plate Halo", blockNo = 1,
            hasSideSwitch = true, audioPrefix = "plate_halo",
            category = "杠铃片", difficulty = 2, equipment = "10 kg",
            tipText = "双向前后交替绕头,核心收紧"
        ),
        Exercise(
            id = 3, chineseName = "杠铃片对角斜劈", englishName = "Plate Diagonal Chop", blockNo = 1,
            hasSideSwitch = true, audioPrefix = "plate_diagonal_chop",
            category = "杠铃片", difficulty = 3, equipment = "10 kg",
            tipText = "从右上到左下发力,躯干随之旋转"
        ),
        Exercise(
            id = 4, chineseName = "深蹲前推", englishName = "Squat to Chest Press", blockNo = 1,
            hasSideSwitch = false, audioPrefix = "squat_chest_press",
            category = "杠铃片", difficulty = 4, equipment = "10 kg",
            tipText = "屈髋下蹲,起身同时水平前推"
        ),
        Exercise(
            id = 5, chineseName = "高抬腿跑", englishName = "High Knees", blockNo = 2,
            hasSideSwitch = false, audioPrefix = "high_knees",
            category = "徒手", difficulty = 2, equipment = "徒手(0kg)",
            tipText = "膝盖抬至髋部高度,前脚掌落地"
        ),
        Exercise(
            id = 6, chineseName = "杠铃片前平举", englishName = "Front Plate Raise", blockNo = 2,
            hasSideSwitch = false, audioPrefix = "front_plate_raise",
            category = "杠铃片", difficulty = 2, equipment = "10 kg",
            tipText = "手臂抬至肩高,肘部微屈"
        ),
        Exercise(
            id = 7, chineseName = "贴胸抱片深蹲", englishName = "Goblet Squat (Chest Hold)", blockNo = 2,
            hasSideSwitch = false, audioPrefix = "goblet_squat",
            category = "杠铃片", difficulty = 3, equipment = "10 kg",
            tipText = "片贴胸口,髋部向后坐"
        ),
        Exercise(
            id = 8, chineseName = "深蹲推举", englishName = "Plate Thruster", blockNo = 2,
            hasSideSwitch = false, audioPrefix = "plate_thruster",
            category = "杠铃片", difficulty = 5, equipment = "10 kg",
            tipText = "蹲底起身,顺势过头推举"
        ),
        Exercise(
            id = 9, chineseName = "滑冰跳触地", englishName = "Skater Hops", blockNo = 3,
            hasSideSwitch = false, audioPrefix = "skater_hops",
            category = "徒手", difficulty = 3, equipment = "徒手(0kg)",
            tipText = "左右横跳,单脚落地缓冲"
        ),
        Exercise(
            id = 10, chineseName = "站姿杠铃片推胸", englishName = "Standing Plate Press", blockNo = 3,
            hasSideSwitch = false, audioPrefix = "standing_plate_press",
            category = "杠铃片", difficulty = 2, equipment = "10 kg",
            tipText = "片贴胸,水平向前推出"
        ),
        Exercise(
            id = 11, chineseName = "杠铃片过肩交替", englishName = "Plate Shoulder Carry", blockNo = 3,
            hasSideSwitch = false, audioPrefix = "plate_shoulder_carry",
            category = "杠铃片", difficulty = 3, equipment = "10 kg",
            tipText = "左右手交替把片从肩侧上送"
        ),
        Exercise(
            id = 12, chineseName = "杠铃片抬起上举", englishName = "Plate Pickup", blockNo = 3,
            hasSideSwitch = false, audioPrefix = "plate_pickup",
            category = "杠铃片", difficulty = 4, equipment = "10 kg",
            tipText = "屈髋拾片,全身发力上举过头"
        ),
        Exercise(
            id = 13, chineseName = "X 形开花跳", englishName = "Star Jumps (X-Jumps)", blockNo = 4,
            hasSideSwitch = false, audioPrefix = "star_jumps",
            category = "徒手", difficulty = 4, equipment = "徒手(0kg)",
            tipText = "四肢同时外展成 X 形"
        ),
        Exercise(
            id = 14, chineseName = "杠铃片颈后臂屈伸", englishName = "Overhead Plate Triceps Ext.", blockNo = 4,
            hasSideSwitch = false, audioPrefix = "plate_triceps_ext",
            category = "杠铃片", difficulty = 2, equipment = "10 kg",
            tipText = "片置脑后,肘部固定伸臂"
        ),
        Exercise(
            id = 15, chineseName = "单腿硬拉前触", englishName = "Single Leg Romanian Deadlift Reach", blockNo = 4,
            hasSideSwitch = true, audioPrefix = "single_leg_rdl",
            category = "杠铃片", difficulty = 3, equipment = "10 kg",
            tipText = "单腿支撑,躯干前倾触地"
        ),
        Exercise(
            id = 16, chineseName = "后撤弓步转体", englishName = "Reverse Lunge with Torso Twist", blockNo = 4,
            hasSideSwitch = true, audioPrefix = "reverse_lunge_twist",
            category = "杠铃片", difficulty = 4, equipment = "10 kg",
            tipText = "后撤一步,躯干向持片侧转体"
        ),
        Exercise(
            id = 17, chineseName = "杠铃片深蹲开合推", englishName = "Plate Squat Jack Press", blockNo = 4,
            hasSideSwitch = false, audioPrefix = "plate_squat_jack_press",
            category = "杠铃片", difficulty = 5, equipment = "10 kg",
            tipText = "蹲起同时开合跳并推片过头"
        )
    )

    private val byId: Map<Int, Exercise> = DEFAULT_EXERCISES.associateBy { it.id }

    fun byId(id: Int): Exercise? = byId[id]

    /** 按 id 列表还原动作序列,忽略未知 id。 */
    fun fromIds(ids: List<Int>): List<Exercise> = ids.mapNotNull { byId[it] }

    fun idsOf(exercises: List<Exercise>): List<Int> = exercises.map { it.id }
}
