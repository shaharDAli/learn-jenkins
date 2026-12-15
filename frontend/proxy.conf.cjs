const target = process.env.ORDER_API_URL || 'http://localhost:8080';

module.exports = {
  '/api/**': { target, secure: false },
  '/actuator/**': { target, secure: false },
};
