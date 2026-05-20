package netdisk.util;

import netdisk.dao.GroupDAO;
import netdisk.dao.OrderDAO;
import netdisk.model.Group;
import netdisk.model.Order;
import netdisk.model.User;

import java.sql.SQLException;
import java.util.List;

public class QuotaUtil {
    
    /**
     * 计算用户的真实配额 = 用户所在组配额 + 用户已购买配额
     * 
     * @param user 用户对象
     * @return 用户的真实配额
     */
    public static long calculateRealQuota(User user) {
        try {
            // 获取用户所在组的配额
            long groupQuota = 0;
            if (user.getGroupId() != null) {
                GroupDAO groupDAO = new GroupDAO();
                Group group = groupDAO.getGroupById(user.getGroupId());
                if (group != null) {
                    groupQuota = group.getQuota();
                }
            }
            
            // 获取用户已购买的配额
            long purchasedQuota = 0;
            OrderDAO orderDAO = new OrderDAO();
            List<Order> orders = orderDAO.getOrdersByUserId(user.getId());
            for (Order order : orders) {
                purchasedQuota += (long) (order.getQuotaGB() * 1024 * 1024 * 1024); // 转换为字节
            }
            
            return groupQuota + purchasedQuota;
        } catch (SQLException e) {
            e.printStackTrace();
            // 如果计算失败，返回用户当前配额作为备用
            return user.getQuota();
        }
    }
    
    /**
     * 更新用户的真实配额（组配额 + 已购买配额）
     * 
     * @param user 用户对象
     */
    public static void updateRealQuota(User user) {
        long realQuota = calculateRealQuota(user);
        user.setQuota(realQuota);
    }
}